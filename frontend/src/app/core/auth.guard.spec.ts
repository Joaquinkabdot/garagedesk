import { TestBed } from '@angular/core/testing';
import { ActivatedRouteSnapshot, RouterStateSnapshot, UrlTree, provideRouter } from '@angular/router';
import { authGuard, roleGuard } from './auth.guard';
import { AuthService } from './auth.service';

describe('route guards', () => {
  let auth: jasmine.SpyObj<AuthService>;
  const route = {} as ActivatedRouteSnapshot;
  const state = {} as RouterStateSnapshot;

  beforeEach(() => {
    auth = jasmine.createSpyObj<AuthService>('AuthService', ['token', 'hasRole']);
    TestBed.configureTestingModule({ providers: [provideRouter([]), { provide: AuthService, useValue: auth }] });
  });

  it('authGuard lets logged-in users through and sends others to /login', () => {
    auth.token.and.returnValue('jwt');
    expect(TestBed.runInInjectionContext(() => authGuard(route, state))).toBeTrue();

    auth.token.and.returnValue(null);
    const result = TestBed.runInInjectionContext(() => authGuard(route, state)) as UrlTree;
    expect(result.toString()).toBe('/login');
  });

  it('roleGuard redirects users without the role to the dashboard', () => {
    auth.hasRole.and.returnValue(false);
    const result = TestBed.runInInjectionContext(() => roleGuard('ADMIN')(route, state)) as UrlTree;
    expect(result.toString()).toBe('/');
    expect(auth.hasRole).toHaveBeenCalledWith('ADMIN');
  });
});
