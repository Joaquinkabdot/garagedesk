import { DatePipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { addDays, isoDate, startOfWeek, toInstant } from '../../core/dates';
import { Appointment, AppointmentStatus, Customer, SERVICE_TYPES, ServiceType } from '../../core/models';
import { describeError } from '../../core/problem';
import { StatusBadgeComponent } from '../../shared/status-badge.component';

const NEXT_ACTIONS: Record<AppointmentStatus, { status: AppointmentStatus; label: string }[]> = {
  SCHEDULED: [
    { status: 'IN_PROGRESS', label: 'Start' },
    { status: 'CANCELLED', label: 'Cancel' },
  ],
  IN_PROGRESS: [{ status: 'COMPLETED', label: 'Complete' }],
  COMPLETED: [],
  CANCELLED: [],
};

@Component({
  selector: 'app-appointments',
  standalone: true,
  imports: [DatePipe, FormsModule, StatusBadgeComponent],
  template: `
    <div class="page-header">
      <div>
        <h1>Appointments</h1>
        <p>Week of {{ weekStart() | date: 'd MMMM y' }}</p>
      </div>
      <div class="row">
        <button class="secondary" (click)="moveWeek(-7)">← Previous</button>
        <button class="secondary" (click)="moveWeek(0)">This week</button>
        <button class="secondary" (click)="moveWeek(7)">Next →</button>
      </div>
    </div>

    <div class="grid two">
      <div class="stack">
        @if (actionError()) {
          <div class="alert error">{{ actionError() }}</div>
        }
        @for (day of days(); track day.date) {
          <div class="card">
            <h2>{{ day.date | date: 'EEEE d MMM' }} <span class="muted">· {{ day.items.length }} jobs</span></h2>
            @if (day.items.length === 0) {
              <div class="muted">Nothing booked.</div>
            } @else {
              <table>
                <tbody>
                  @for (a of day.items; track a.id) {
                    <tr>
                      <td class="mono" style="width: 110px">{{ a.startsAt | date: 'HH:mm' }}–{{ a.endsAt | date: 'HH:mm' }}</td>
                      <td><strong>{{ a.plate }}</strong><br /><span class="muted">{{ a.vehicle }} · {{ a.customerName }}</span></td>
                      <td>{{ serviceLabel(a.serviceType) }}@if (a.notes) {<br /><span class="muted">{{ a.notes }}</span>}</td>
                      <td><app-status-badge [status]="a.status" /></td>
                      <td class="num">
                        @for (action of actions(a.status); track action.status) {
                          <button class="small" [class.secondary]="action.status === 'CANCELLED'" (click)="change(a, action.status)">
                            {{ action.label }}
                          </button>
                        }
                      </td>
                    </tr>
                  }
                </tbody>
              </table>
            }
          </div>
        }
      </div>

      <form class="card stack" (ngSubmit)="book()">
        <h2>Book a vehicle</h2>
        <label>Customer or plate
          <input name="q" [(ngModel)]="query" (ngModelChange)="search($event)" placeholder="e.g. García or 1234LMN" />
        </label>
        @if (matches().length > 0) {
          <label>Vehicle
            <select name="vehicle" [(ngModel)]="vehicleId" required>
              <option [ngValue]="null" disabled>Choose a vehicle</option>
              @for (c of matches(); track c.id) {
                <optgroup [label]="c.fullName">
                  @for (v of c.vehicles; track v.id) {
                    <option [ngValue]="v.id">{{ v.plate }} · {{ v.make }} {{ v.model }}</option>
                  }
                </optgroup>
              }
            </select>
          </label>
        }
        <div class="form-grid">
          <label>Day <input type="date" name="day" [(ngModel)]="day" required /></label>
          <label>From <input type="time" name="from" step="900" [(ngModel)]="from" required /></label>
          <label>To <input type="time" name="to" step="900" [(ngModel)]="to" required /></label>
        </div>
        <label>Service
          <select name="service" [(ngModel)]="serviceType">
            @for (s of serviceTypes; track s.value) { <option [value]="s.value">{{ s.label }}</option> }
          </select>
        </label>
        <label>Notes <input name="notes" [(ngModel)]="notes" maxlength="1000" /></label>
        @if (bookingError()) { <div class="alert error">{{ bookingError() }}</div> }
        @if (booked()) { <div class="alert ok">Booked {{ booked() }}.</div> }
        <button type="submit" [disabled]="!vehicleId || !day || !from || !to">Book</button>
        <small class="muted">Bookings are checked against opening hours, bay capacity and the vehicle's other jobs.</small>
      </form>
    </div>
  `,
})
export class AppointmentsComponent implements OnInit {
  private readonly api = inject(ApiService);

  protected readonly serviceTypes = SERVICE_TYPES;
  protected readonly weekStart = signal(startOfWeek(new Date()));
  protected readonly appointments = signal<Appointment[]>([]);
  protected readonly matches = signal<Customer[]>([]);
  protected readonly actionError = signal<string | null>(null);
  protected readonly bookingError = signal<string | null>(null);
  protected readonly booked = signal<string | null>(null);

  protected query = '';
  protected vehicleId: number | null = null;
  protected day = isoDate(new Date());
  protected from = '09:00';
  protected to = '10:00';
  protected serviceType: ServiceType = 'OIL_SERVICE';
  protected notes = '';

  protected readonly days = computed(() =>
    [0, 1, 2, 3, 4].map((offset) => {
      const date = isoDate(addDays(this.weekStart(), offset));
      return { date, items: this.appointments().filter((a) => isoDate(new Date(a.startsAt)) === date) };
    }),
  );

  ngOnInit(): void {
    this.load();
  }

  protected moveWeek(days: number): void {
    this.weekStart.set(days === 0 ? startOfWeek(new Date()) : addDays(this.weekStart(), days));
    this.load();
  }

  protected search(q: string): void {
    if (q.trim().length < 2) {
      this.matches.set([]);
      return;
    }
    this.api.searchCustomers(q.trim()).subscribe((page) => {
      this.matches.set(page.items.filter((c) => c.vehicles.length > 0));
      const first = page.items.flatMap((c) => c.vehicles)[0];
      this.vehicleId = first?.id ?? null;
    });
  }

  protected book(): void {
    if (this.vehicleId === null) {
      return;
    }
    this.bookingError.set(null);
    this.booked.set(null);
    this.api
      .bookAppointment({
        vehicleId: this.vehicleId,
        startsAt: toInstant(this.day, this.from),
        endsAt: toInstant(this.day, this.to),
        serviceType: this.serviceType,
        notes: this.notes || undefined,
      })
      .subscribe({
        next: (a) => {
          this.booked.set(`${a.plate} on ${new Date(a.startsAt).toLocaleString('es-ES')}`);
          this.load();
        },
        error: (e: unknown) => this.bookingError.set(describeError(e)),
      });
  }

  protected change(a: Appointment, status: AppointmentStatus): void {
    this.actionError.set(null);
    this.api.changeStatus(a.id, status).subscribe({
      next: (updated) => this.appointments.update((list) => list.map((x) => (x.id === updated.id ? updated : x))),
      error: (e: unknown) => this.actionError.set(describeError(e)),
    });
  }

  protected actions(status: AppointmentStatus) {
    return NEXT_ACTIONS[status];
  }

  protected serviceLabel(type: string): string {
    return SERVICE_TYPES.find((s) => s.value === type)?.label ?? type;
  }

  private load(): void {
    const from = isoDate(this.weekStart());
    const to = isoDate(addDays(this.weekStart(), 6));
    this.api.appointments(from, to).subscribe({
      next: (list) => this.appointments.set(list),
      error: (e: unknown) => this.actionError.set(describeError(e)),
    });
  }
}
