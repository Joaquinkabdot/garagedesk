import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { Router } from '@angular/router';
import { Observable, tap } from 'rxjs';
import { CurrentUser, LoginResponse, Role } from './models';

const STORAGE_KEY = 'garagedesk.session';

interface Session {
  token: string;
  expiresAt: string;
  user: CurrentUser;
}

/** Holds the JWT session in a signal (and localStorage, so a page reload keeps you logged in). */
@Injectable({ providedIn: 'root' })
export class AuthService {
  private readonly http = inject(HttpClient);
  private readonly router = inject(Router);
  private readonly session = signal<Session | null>(this.restore());

  readonly user = computed(() => this.session()?.user ?? null);
  readonly isLoggedIn = computed(() => this.session() !== null);

  login(email: string, password: string): Observable<LoginResponse> {
    return this.http.post<LoginResponse>('/api/auth/login', { email, password }).pipe(
      tap((res) => {
        const session: Session = { token: res.accessToken, expiresAt: res.expiresAt, user: res.user };
        localStorage.setItem(STORAGE_KEY, JSON.stringify(session));
        this.session.set(session);
      }),
    );
  }

  logout(): void {
    localStorage.removeItem(STORAGE_KEY);
    this.session.set(null);
    void this.router.navigate(['/login']);
  }

  token(): string | null {
    const current = this.session();
    if (current && this.isExpired(current)) {
      localStorage.removeItem(STORAGE_KEY);
      this.session.set(null);
      return null;
    }
    return current?.token ?? null;
  }

  hasRole(...roles: Role[]): boolean {
    const role = this.user()?.role;
    return role !== undefined && roles.includes(role);
  }

  private restore(): Session | null {
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      const session = raw ? (JSON.parse(raw) as Session) : null;
      return session && !this.isExpired(session) ? session : null;
    } catch {
      return null;
    }
  }

  private isExpired(session: Session): boolean {
    return new Date(session.expiresAt).getTime() <= Date.now();
  }
}
