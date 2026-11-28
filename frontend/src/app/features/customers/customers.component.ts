import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { AuthService } from '../../core/auth.service';
import { Customer } from '../../core/models';
import { describeError } from '../../core/problem';

@Component({
  selector: 'app-customers',
  standalone: true,
  imports: [FormsModule],
  template: `
    <div class="page-header">
      <div>
        <h1>Customers</h1>
        <p>Search by name, phone or plate.</p>
      </div>
      <input style="width: 280px" [(ngModel)]="query" (ngModelChange)="load()" placeholder="Search…" />
    </div>

    <div class="grid two">
      <div class="card">
        @if (customers().length === 0) {
          <div class="empty">No customers found.</div>
        } @else {
          <table>
            <thead><tr><th>Name</th><th>Phone</th><th>NIF/CIF</th><th>Vehicles</th></tr></thead>
            <tbody>
              @for (c of customers(); track c.id) {
                <tr class="clickable" [class.selected]="selected()?.id === c.id" (click)="selected.set(c)">
                  <td><strong>{{ c.fullName }}</strong><br /><span class="muted">{{ c.email }}</span></td>
                  <td>{{ c.phone }}</td>
                  <td class="mono">{{ c.taxId }}</td>
                  <td>
                    @for (v of c.vehicles; track v.id) { <span class="badge">{{ v.plate }}</span> }
                  </td>
                </tr>
              }
            </tbody>
          </table>
        }
      </div>

      <div class="stack">
        @if (canEdit) {
          @if (selected(); as c) {
            <form class="card stack" (ngSubmit)="addVehicle(c)">
              <h2>Add a vehicle for {{ c.fullName }}</h2>
              <div class="form-grid">
                <label>Plate <input name="plate" [(ngModel)]="vehicle.plate" required /></label>
                <label>Make <input name="make" [(ngModel)]="vehicle.make" required /></label>
                <label>Model <input name="model" [(ngModel)]="vehicle.model" required /></label>
                <label>Year <input name="year" type="number" [(ngModel)]="vehicle.modelYear" /></label>
              </div>
              <button type="submit">Add vehicle</button>
            </form>
          }
          <form class="card stack" (ngSubmit)="create()">
            <h2>New customer</h2>
            <label>Full name <input name="fullName" [(ngModel)]="draft.fullName" required /></label>
            <div class="form-grid">
              <label>Phone <input name="phone" [(ngModel)]="draft.phone" required /></label>
              <label>NIF/CIF <input name="taxId" [(ngModel)]="draft.taxId" /></label>
            </div>
            <label>Email <input name="email" type="email" [(ngModel)]="draft.email" /></label>
            <button type="submit">Create customer</button>
          </form>
        }
        @if (error()) { <div class="alert error">{{ error() }}</div> }
      </div>
    </div>
  `,
})
export class CustomersComponent implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly canEdit = inject(AuthService).hasRole('ADMIN', 'RECEPTION');

  protected readonly customers = signal<Customer[]>([]);
  protected readonly selected = signal<Customer | null>(null);
  protected readonly error = signal<string | null>(null);
  protected query = '';
  protected draft = { fullName: '', phone: '', email: '', taxId: '' };
  protected vehicle = { plate: '', make: '', model: '', modelYear: null as number | null };

  ngOnInit(): void {
    this.load();
  }

  protected load(): void {
    this.api.searchCustomers(this.query).subscribe({
      next: (page) => this.customers.set(page.items),
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }

  protected create(): void {
    this.error.set(null);
    const body = { ...this.draft, email: this.draft.email || null, taxId: this.draft.taxId || null };
    this.api.createCustomer(body).subscribe({
      next: (c) => {
        this.draft = { fullName: '', phone: '', email: '', taxId: '' };
        this.selected.set(c);
        this.load();
      },
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }

  protected addVehicle(customer: Customer): void {
    this.error.set(null);
    this.api.addVehicle(customer.id, this.vehicle).subscribe({
      next: () => {
        this.vehicle = { plate: '', make: '', model: '', modelYear: null };
        this.load();
      },
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }
}
