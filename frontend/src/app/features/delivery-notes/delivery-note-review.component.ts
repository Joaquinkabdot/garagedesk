import { CurrencyPipe, DatePipe, DecimalPipe, PercentPipe } from '@angular/common';
import { Component, computed, input, output } from '@angular/core';
import { DeliveryNote, DeliveryNoteLine, Part } from '../../core/models';

export interface LineAssignment {
  lineId: number;
  partId: number | null;
}

/** Review step of the intake: every extracted line, how it was matched, and a way to fix it. */
@Component({
  selector: 'app-delivery-note-review',
  standalone: true,
  imports: [CurrencyPipe, DatePipe, DecimalPipe, PercentPipe],
  template: `
    @let n = note();
    <div class="card stack">
      <div class="row">
        <div>
          <h2 style="margin: 0">{{ n.supplierName ?? 'Unknown supplier' }}</h2>
          <div class="muted">
            CIF {{ n.supplierTaxId ?? '—' }} · Note {{ n.noteNumber ?? '—' }} ·
            {{ n.noteDate ? (n.noteDate | date: 'dd/MM/yyyy') : 'no date' }}
          </div>
        </div>
        <span class="spacer"></span>
        <span class="badge info" title="Extractor that read this note">{{ n.extractionProvider }}</span>
        <span class="badge" [class.ok]="n.status === 'CONFIRMED'">{{ n.status === 'CONFIRMED' ? 'Booked into stock' : 'Draft' }}</span>
      </div>

      @if (n.warnings.length > 0) {
        <div class="alert warn" data-test="warnings">
          Check before confirming:
          <ul>
            @for (w of n.warnings; track $index) { <li>{{ w }}</li> }
          </ul>
        </div>
      }

      <table>
        <thead>
          <tr><th>Ref.</th><th>Description</th><th class="num">Qty</th><th class="num">Unit</th><th class="num">Amount</th><th>Catalogue match</th></tr>
        </thead>
        <tbody>
          @for (line of n.lines; track line.id) {
            <tr [attr.data-line]="line.position">
              <td class="mono">{{ line.supplierSku ?? '—' }}</td>
              <td>{{ line.description }}</td>
              <td class="num">{{ line.quantity | number: '1.0-2' }}</td>
              <td class="num">{{ line.unitPrice | currency: 'EUR' }}</td>
              <td class="num">{{ line.quantity * line.unitPrice | currency: 'EUR' }}</td>
              <td>
                <div class="row" style="flex-wrap: nowrap">
                  <span class="badge {{ tone(line) }}" data-test="match">{{ matchLabel(line) }}</span>
                  @if (editable()) {
                    <select [value]="line.matchedPartId ?? ''" (change)="onSelect(line, $any($event.target).value)"
                            [attr.aria-label]="'Catalogue part for line ' + line.position">
                      <option value="">Create new part</option>
                      @for (p of parts(); track p.id) {
                        <option [value]="p.id" [selected]="p.id === line.matchedPartId">{{ p.sku }} · {{ p.name }}</option>
                      }
                    </select>
                  } @else if (line.matchedPartSku) {
                    <span class="mono">{{ line.matchedPartSku }}</span>
                  }
                </div>
              </td>
            </tr>
          }
          <tr>
            <td colspan="4"><strong>Total before VAT</strong></td>
            <td class="num"><strong>{{ total() | currency: 'EUR' }}</strong></td>
            <td class="muted">{{ needsReview() }} line(s) need a look</td>
          </tr>
        </tbody>
      </table>

      @if (editable()) {
        <div class="row">
          <button (click)="confirmed.emit()" data-test="confirm">Confirm and book {{ n.lines.length }} lines into stock</button>
          <button class="danger" (click)="discarded.emit()">Discard draft</button>
        </div>
      } @else if (n.confirmedAt) {
        <div class="muted">Booked by {{ n.confirmedBy }} on {{ n.confirmedAt | date: 'dd/MM/yyyy HH:mm' }}.</div>
      }
    </div>
  `,
})
export class DeliveryNoteReviewComponent {
  readonly note = input.required<DeliveryNote>();
  readonly parts = input<Part[]>([]);
  readonly assigned = output<LineAssignment>();
  readonly confirmed = output<void>();
  readonly discarded = output<void>();

  protected readonly editable = computed(() => this.note().status === 'DRAFT');
  protected readonly total = computed(() =>
    this.note().lines.reduce((sum, l) => sum + Math.round(l.quantity * l.unitPrice * 100) / 100, 0),
  );
  /** Fuzzy matches and new parts are the lines a person should double-check. */
  protected readonly needsReview = computed(
    () => this.note().lines.filter((l) => l.matchMethod === 'NAME' || l.matchMethod === 'NONE').length,
  );

  protected matchLabel(line: DeliveryNoteLine): string {
    switch (line.matchMethod) {
      case 'SKU':
        return 'Exact ref.';
      case 'NAME':
        return `Similar name ${Math.round(line.matchConfidence * 100)} %`;
      case 'MANUAL':
        return 'Chosen by you';
      case 'NONE':
        return 'New part';
    }
  }

  protected tone(line: DeliveryNoteLine): string {
    return { SKU: 'ok', MANUAL: 'ok', NAME: 'warn', NONE: 'info' }[line.matchMethod];
  }

  protected onSelect(line: DeliveryNoteLine, value: string): void {
    this.assigned.emit({ lineId: line.id, partId: value === '' ? null : Number(value) });
  }
}
