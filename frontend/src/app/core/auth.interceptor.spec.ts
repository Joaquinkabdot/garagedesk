import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { authInterceptor } from './auth.interceptor';
import { AuthService } from './auth.service';

describe('authInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let auth: jasmine.SpyObj<AuthService>;

  beforeEach(() => {
    auth = jasmine.createSpyObj<AuthService>('AuthService', ['token', 'logout']);
    auth.token.and.returnValue('abc.def.ghi');
    TestBed.configureTestingModule({
      providers: [
        provideHttpClient(withInterceptors([authInterceptor])),
        provideHttpClientTesting(),
        { provide: AuthService, useValue: auth },
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  afterEach(() => backend.verify());

  it('adds the bearer token to API calls', () => {
    http.get('/api/parts').subscribe();
    expect(backend.expectOne('/api/parts').request.headers.get('Authorization')).toBe('Bearer abc.def.ghi');
  });

  it('does not send the token to the login endpoint or to static assets', () => {
    http.post('/api/auth/login', {}).subscribe();
    http.get('samples/albaran.txt').subscribe();

    expect(backend.expectOne('/api/auth/login').request.headers.has('Authorization')).toBeFalse();
    expect(backend.expectOne('samples/albaran.txt').request.headers.has('Authorization')).toBeFalse();
  });

  it('logs out when the API rejects the token', () => {
    let failed = false;
    http.get('/api/dashboard').subscribe({ error: () => (failed = true) });

    backend.expectOne('/api/dashboard').flush({}, { status: 401, statusText: 'Unauthorized' });

    expect(failed).toBeTrue();
    expect(auth.logout).toHaveBeenCalled();
  });

  it('keeps the session on other errors such as 409 business rule violations', () => {
    http.post('/api/appointments', {}).subscribe({ error: () => undefined });

    backend.expectOne('/api/appointments').flush({ code: 'no-bay-available' }, { status: 409, statusText: 'Conflict' });

    expect(auth.logout).not.toHaveBeenCalled();
  });
});
