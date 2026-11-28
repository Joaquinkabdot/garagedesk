import { CurrencyPipe, DatePipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { addDays, isoDate } from '../../core/dates';
import { Appointment, Invoice, InvoiceSummary, Part } from '../../core/models';
import { describeError } from '../../core/problem';
import { previewTotals } from './invoice-math';

interface LabourDraft {
  description: string;
  hours: number;
  hourlyRate: number;
}

interface PartDraft {
  partId: number | null;
  quantity: number;
}

const VAT_RATE = 0.21;

@Component({
  selector: 'app-invoices',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, DecimalPipe, FormsModule],
  template: `
    <div class="page-header">
      <div>
        <h1>Invoices</h1>
        <p>Correlative numbering per year; parts are taken out of stock when an invoice is issued.</p>
      </div>
      <button (click)="startNew()">New invoice</button>
    </div>
    @if (error()) { <div class="alert error">{{ error() }}</div> }

    <div class="grid two">
      <div class="card">
        <table>
          <thead><tr><th>Number</th><th>Date</th><th>Customer</th><th class="num">Total</th><th>Status</th></tr></thead>
          <tbody>
            @for (i of invoices(); track i.id) {
              <tr class="clickable" [class.selected]="selected()?.id === i.id" (click)="open(i.id)">
                <td class="mono">{{ i.number }}</td>
                <td>{{ i.issuedOn | date: 'dd/MM/yyyy' }}</td>
                <td>{{ i.customerName }}</td>
                <td class="num">{{ i.total | currency: 'EUR' }}</td>
                <td><span class="badge" [class.ok]="i.status === 'PAID'">{{ i.status === 'PAID' ? 'Paid' : 'Issued' }}</span></td>
              </tr>
            } @empty {
              <tr><td colspan="5" class="empty">No invoices yet.</td></tr>
            }
          </tbody>
        </table>
      </div>

      @if (creating()) {
        <form class="card stack" (ngSubmit)="issue()">
          <h2>New invoice</h2>
          <label>Completed job
            <select name="appointment" [(ngModel)]="appointmentId" required>
              <option [ngValue]="null" disabled>Choose a completed appointment</option>
              @for (a of completed(); track a.id) {
                <option [ngValue]="a.id">{{ a.startsAt | date: 'dd/MM' }} · {{ a.plate }} · {{ a.customerName }}</option>
              }
            </select>
          </label>
          <strong>Labour</strong>
          @for (l of labour; track $index) {
            <div class="row">
              <input style="flex: 3" [name]="'ld' + $index" [(ngModel)]="l.description" placeholder="Description" />
              <input style="width: 70px" type="number" step="0.25" [name]="'lh' + $index" [(ngModel)]="l.hours" title="Hours" />
              <input style="width: 80px" type="number" step="0.5" [name]="'lr' + $index" [(ngModel)]="l.hourlyRate" title="€/h" />
            </div>
          }
          <button type="button" class="ghost" (click)="labour.push({ description: '', hours: 1, hourlyRate: 48 })">+ labour line</button>
          <strong>Parts</strong>
          @for (p of partLines; track $index) {
            <div class="row">
              <select style="flex: 3" [name]="'pp' + $index" [(ngModel)]="p.partId">
                <option [ngValue]="null">Choose a part</option>
                @for (part of parts(); track part.id) {
                  <option [ngValue]="part.id">{{ part.sku }} · {{ part.name }} ({{ part.stockQuantity | number: '1.0-2' }} in stock)</option>
                }
              </select>
              <input style="width: 70px" type="number" step="1" [name]="'pq' + $index" [(ngModel)]="p.quantity" />
            </div>
          }
          <button type="button" class="ghost" (click)="partLines.push({ partId: null, quantity: 1 })">+ part line</button>
          @let t = totals();
          <table>
            <tr><td>Subtotal</td><td class="num">{{ t.subtotal | currency: 'EUR' }}</td></tr>
            <tr><td>VAT 21 %</td><td class="num">{{ t.vat | currency: 'EUR' }}</td></tr>
            <tr><td><strong>Total</strong></td><td class="num"><strong>{{ t.total | currency: 'EUR' }}</strong></td></tr>
          </table>
          <div class="row">
            <button type="submit" [disabled]="!appointmentId">Issue invoice</button>
            <button type="button" class="secondary" (click)="creating.set(false)">Cancel</button>
          </div>
        </form>
      } @else {
        @if (selected(); as inv) {
        <div class="card stack">
          <div class="row">
            <h2 style="margin: 0">Invoice {{ inv.number }}</h2>
            <span class="spacer"></span>
            @if (inv.status === 'ISSUED') { <button class="small" (click)="pay(inv)">Mark as paid</button> }
            @else { <span class="badge ok">Paid {{ inv.paidAt | date: 'dd/MM/yyyy' }}</span> }
          </div>
          <div class="muted">{{ inv.customerName }} · {{ inv.customerTaxId }} · {{ inv.issuedOn | date: 'longDate' }}</div>
          <table>
            <thead><tr><th>Concept</th><th class="num">Qty</th><th class="num">Price</th><th class="num">Amount</th></tr></thead>
            <tbody>
              @for (l of inv.lines; track l.position) {
                <tr>
                  <td>{{ l.description }}</td>
                  <td class="num">{{ l.quantity | number: '1.0-2' }}</td>
                  <td class="num">{{ l.unitPrice | currency: 'EUR' }}</td>
                  <td class="num">{{ l.lineTotal | currency: 'EUR' }}</td>
                </tr>
              }
              <tr><td colspan="3">Taxable base</td><td class="num">{{ inv.subtotal | currency: 'EUR' }}</td></tr>
              <tr><td colspan="3">VAT {{ inv.vatRate * 100 | number: '1.0-0' }} %</td><td class="num">{{ inv.vatAmount | currency: 'EUR' }}</td></tr>
              <tr><td colspan="3"><strong>Total</strong></td><td class="num"><strong>{{ inv.total | currency: 'EUR' }}</strong></td></tr>
            </tbody>
          </table>
        </div>
        }
      }
    </div>
  `,
})
export class InvoicesComponent implements OnInit {
  private readonly api = inject(ApiService);

  protected readonly invoices = signal<InvoiceSummary[]>([]);
  protected readonly selected = signal<Invoice | null>(null);
  protected readonly creating = signal(false);
  protected readonly completed = signal<Appointment[]>([]);
  protected readonly parts = signal<Part[]>([]);
  protected readonly error = signal<string | null>(null);

  protected appointmentId: number | null = null;
  protected labour: LabourDraft[] = [];
  protected partLines: PartDraft[] = [];

  ngOnInit(): void {
    this.loadList();
  }

  /** Live preview while the form is edited; the drafts are plain mutable arrays bound with ngModel. */
  protected totals() {
    const lines = [
      ...this.labour.map((l) => ({ quantity: Number(l.hours) || 0, unitPrice: Number(l.hourlyRate) || 0 })),
      ...this.partLines.map((p) => ({
        quantity: Number(p.quantity) || 0,
        unitPrice: this.parts().find((part) => part.id === p.partId)?.salePrice ?? 0,
      })),
    ];
    return previewTotals(lines, VAT_RATE);
  }

  protected startNew(): void {
    this.creating.set(true);
    this.appointmentId = null;
    this.labour = [{ description: 'Mano de obra', hours: 1, hourlyRate: 48 }];
    this.partLines = [];
    const today = new Date();
    this.api.appointments(isoDate(addDays(today, -30)), isoDate(today)).subscribe((list) =>
      this.completed.set(list.filter((a) => a.status === 'COMPLETED')),
    );
    this.api.parts().subscribe((page) => this.parts.set(page.items));
  }

  protected issue(): void {
    if (this.appointmentId === null) {
      return;
    }
    this.error.set(null);
    this.api
      .issueInvoice({
        appointmentId: this.appointmentId,
        labour: this.labour.filter((l) => l.description.trim() !== ''),
        parts: this.partLines
          .filter((p): p is { partId: number; quantity: number } => p.partId !== null)
          .map((p) => ({ partId: p.partId, quantity: p.quantity })),
      })
      .subscribe({
        next: (inv) => {
          this.creating.set(false);
          this.selected.set(inv);
          this.loadList();
        },
        error: (e: unknown) => this.error.set(describeError(e)),
      });
  }

  protected open(id: number): void {
    this.creating.set(false);
    this.api.invoice(id).subscribe({
      next: (inv) => this.selected.set(inv),
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }

  protected pay(inv: Invoice): void {
    this.api.markPaid(inv.id).subscribe({
      next: (updated) => {
        this.selected.set(updated);
        this.loadList();
      },
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }

  private loadList(): void {
    this.api.invoices().subscribe({
      next: (page) => this.invoices.set(page.items),
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }
}
