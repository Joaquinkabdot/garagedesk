import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Router } from '@angular/router';
import { AuthService } from '../../core/auth.service';
import { describeError } from '../../core/problem';

@Component({
  selector: 'app-login',
  standalone: true,
  imports: [FormsModule],
  styles: `
    .wrap { min-height: 100vh; display: grid; place-items: center; background: linear-gradient(160deg, #151b26 0%, #1f2b44 100%); }
    .card { width: 360px; padding: 28px; }
    .brand { display: flex; align-items: center; gap: 10px; font-weight: 700; font-size: 18px; margin-bottom: 4px; }
    .mark { background: var(--primary); color: #fff; border-radius: 8px; width: 32px; height: 32px; display: grid; place-items: center; }
    form { display: flex; flex-direction: column; gap: 12px; margin-top: 18px; }
    .hint { font-size: 12px; color: var(--muted); margin-top: 14px; line-height: 1.5; }
  `,
  template: `
    <div class="wrap">
      <div class="card">
        <div class="brand"><span class="mark">G</span> GarageDesk</div>
        <p class="muted">Workshop appointments, invoices and stock intake.</p>
        <form (ngSubmit)="submit()">
          <label>Email <input name="email" type="email" autocomplete="username" [(ngModel)]="email" required /></label>
          <label>Password
            <input name="password" type="password" autocomplete="current-password" [(ngModel)]="password" required />
          </label>
          @if (error()) {
            <div class="alert error" role="alert">{{ error() }}</div>
          }
          <button type="submit" [disabled]="busy() || !email || !password">{{ busy() ? 'Signing in…' : 'Sign in' }}</button>
        </form>
        <p class="hint">Demo data (docker compose): <span class="mono">admin&#64;garagedesk.dev</span>,
          <span class="mono">recepcion&#64;garagedesk.dev</span> or <span class="mono">mecanico&#64;garagedesk.dev</span>,
          password <span class="mono">garagedesk</span>.</p>
      </div>
    </div>
  `,
})
export class LoginComponent {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  protected email = '';
  protected password = '';
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected submit(): void {
    this.busy.set(true);
    this.error.set(null);
    this.auth.login(this.email.trim(), this.password).subscribe({
      next: () => void this.router.navigate(['/']),
      error: (err: unknown) => {
        this.error.set(describeError(err));
        this.busy.set(false);
      },
    });
  }
}
