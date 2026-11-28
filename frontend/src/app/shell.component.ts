import { Component, inject } from '@angular/core';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth.service';
import { Role } from './core/models';

interface NavItem {
  path: string;
  label: string;
  icon: string;
  roles?: Role[];
}

@Component({
  selector: 'app-shell',
  standalone: true,
  imports: [RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="layout">
      <aside class="sidebar">
        <div class="brand"><span class="brand-mark">G</span> GarageDesk</div>
        <nav>
          @for (item of visibleNav(); track item.path) {
            <a [routerLink]="item.path" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: item.path === '/' }">
              <span class="nav-icon" aria-hidden="true">{{ item.icon }}</span>{{ item.label }}
            </a>
          }
        </nav>
        @if (auth.user(); as user) {
          <div class="user">
            <div>
              <strong>{{ user.fullName }}</strong>
              <small>{{ user.role.toLowerCase() }}</small>
            </div>
            <button class="ghost" (click)="auth.logout()">Log out</button>
          </div>
        }
      </aside>
      <main class="content">
        <router-outlet />
      </main>
    </div>
  `,
})
export class ShellComponent {
  protected readonly auth = inject(AuthService);

  private readonly nav: NavItem[] = [
    { path: '/', label: 'Dashboard', icon: '▦' },
    { path: '/appointments', label: 'Appointments', icon: '◷' },
    { path: '/customers', label: 'Customers', icon: '☺' },
    { path: '/invoices', label: 'Invoices', icon: '€', roles: ['ADMIN', 'RECEPTION'] },
    { path: '/inventory', label: 'Inventory', icon: '▤' },
    { path: '/delivery-notes', label: 'Delivery notes', icon: '⇩', roles: ['ADMIN', 'RECEPTION'] },
  ];

  protected visibleNav(): NavItem[] {
    return this.nav.filter((item) => !item.roles || this.auth.hasRole(...item.roles));
  }
}
