import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { Router, provideRouter } from '@angular/router';
import { AuthService } from './auth.service';
import { LoginResponse } from './models';

describe('AuthService', () => {
  let http: HttpTestingController;

  const response = (expiresInMs: number): LoginResponse => ({
    accessToken: 'jwt-token',
    expiresAt: new Date(Date.now() + expiresInMs).toISOString(),
    user: { email: 'marta@garagedesk.dev', fullName: 'Marta Sánchez', role: 'RECEPTION' },
  });

  function setup(): AuthService {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(), provideHttpClientTesting(), provideRouter([])],
    });
    http = TestBed.inject(HttpTestingController);
    return TestBed.inject(AuthService);
  }

  beforeEach(() => localStorage.clear());
  afterEach(() => http.verify());

  it('logs in, exposes the user and persists the session', () => {
    const auth = setup();

    auth.login('marta@garagedesk.dev', 'pw').subscribe();
    const req = http.expectOne('/api/auth/login');
    expect(req.request.body).toEqual({ email: 'marta@garagedesk.dev', password: 'pw' });
    req.flush(response(60_000));

    expect(auth.isLoggedIn()).toBeTrue();
    expect(auth.user()?.fullName).toBe('Marta Sánchez');
    expect(auth.token()).toBe('jwt-token');
    expect(auth.hasRole('ADMIN', 'RECEPTION')).toBeTrue();
    expect(auth.hasRole('MECHANIC')).toBeFalse();
    expect(localStorage.getItem('garagedesk.session')).toContain('jwt-token');
  });

  it('restores a stored session but ignores an expired one', () => {
    localStorage.setItem('garagedesk.session', JSON.stringify({ token: 't', ...response(-1000) }));

    const auth = setup();

    expect(auth.isLoggedIn()).toBeFalse();
    expect(auth.token()).toBeNull();
  });

  it('logout clears the session and goes to the login page', () => {
    const auth = setup();
    const router = TestBed.inject(Router);
    const navigate = spyOn(router, 'navigate').and.resolveTo(true);
    auth.login('a@b.c', 'pw').subscribe();
    http.expectOne('/api/auth/login').flush(response(60_000));

    auth.logout();

    expect(auth.isLoggedIn()).toBeFalse();
    expect(localStorage.getItem('garagedesk.session')).toBeNull();
    expect(navigate).toHaveBeenCalledWith(['/login']);
  });
});
