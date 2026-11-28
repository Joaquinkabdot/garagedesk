import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';
import { ApiService } from '../../core/api.service';
import { Dashboard, SERVICE_TYPES } from '../../core/models';
import { describeError } from '../../core/problem';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

@Component({
  selector: 'app-dashboard',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, RouterLink, StatusBadgeComponent],
  template: `
    <div class="page-header">
      <div>
        <h1>Good morning</h1>
        <p>{{ data()?.date | date: 'fullDate' }}</p>
      </div>
      <a routerLink="/appointments"><button>Book appointment</button></a>
    </div>

    @if (error()) {
      <div class="alert error">{{ error() }}</div>
    }

    @if (data(); as d) {
      <div class="grid kpis">
        <div class="card kpi"><div class="label">{{ d.scheduleDay === d.date ? 'Jobs today' : 'Jobs next opening day' }}</div><div class="value">{{ d.schedule.length }}</div></div>
        <div class="card kpi"><div class="label">In progress now</div><div class="value">{{ d.inProgress }} / {{ d.bays }} bays</div></div>
        <div class="card kpi"><div class="label">Revenue this month</div><div class="value">{{ d.revenueMonthToDate | currency: 'EUR' }}</div></div>
        <div class="card kpi">
          <div class="label">Parts at or below minimum</div>
          <div class="value">
            {{ d.lowStockParts }}
            @if (d.lowStockParts > 0) { <a routerLink="/inventory" class="badge warn">Reorder</a> }
          </div>
        </div>
      </div>

      <div class="card">
        <h2>
          Schedule ·
          {{ d.scheduleDay === d.date ? 'today' : (d.scheduleDay | date: 'EEEE d MMMM') }}
          @if (d.scheduleDay !== d.date) { <span class="badge">workshop closed today</span> }
        </h2>
        @if (d.schedule.length === 0) {
          <div class="empty">No appointments booked.</div>
        } @else {
          <table>
            <thead><tr><th>Time</th><th>Vehicle</th><th>Customer</th><th>Service</th><th>Status</th></tr></thead>
            <tbody>
              @for (a of d.schedule; track a.id) {
                <tr>
                  <td class="mono">{{ a.startsAt | date: 'HH:mm' }}–{{ a.endsAt | date: 'HH:mm' }}</td>
                  <td><strong>{{ a.plate }}</strong>&nbsp; <span class="muted">{{ a.vehicle }}</span></td>
                  <td>{{ a.customerName }} <span class="muted">{{ a.customerPhone }}</span></td>
                  <td>{{ serviceLabel(a.serviceType) }}</td>
                  <td><app-status-badge [status]="a.status" /></td>
                </tr>
              }
            </tbody>
          </table>
        }
      </div>
    }
  `,
})
export class DashboardComponent implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly data = signal<Dashboard | null>(null);
  protected readonly error = signal<string | null>(null);

  ngOnInit(): void {
    this.api.dashboard().subscribe({
      next: (d) => this.data.set(d),
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }

  protected serviceLabel(type: string): string {
    return SERVICE_TYPES.find((s) => s.value === type)?.label ?? type;
  }
}
