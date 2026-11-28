import { registerLocaleData } from '@angular/common';
import localeEs from '@angular/common/locales/es';
import { LOCALE_ID } from '@angular/core';
import { ComponentFixture, TestBed } from '@angular/core/testing';
import { DeliveryNote, Part } from '../../core/models';
import { DeliveryNoteReviewComponent, LineAssignment } from './delivery-note-review.component';

registerLocaleData(localeEs);

const parts: Part[] = [
  { id: 7, sku: 'W712/75', name: 'Filtro de aceite Mann', stockQuantity: 3, minStock: 4, unitCost: 5.9, salePrice: 11.5, lowStock: true },
  { id: 9, sku: 'BOSCH-BP1023', name: 'Pastillas de freno delanteras Bosch', stockQuantity: 6, minStock: 2, unitCost: 27.4, salePrice: 54, lowStock: false },
];

function draft(overrides: Partial<DeliveryNote> = {}): DeliveryNote {
  return {
    id: 42,
    supplierName: 'RECAMBIOS LA MANCHA S.L.',
    supplierTaxId: 'B13567890',
    noteNumber: 'AL-2026-00871',
    noteDate: '2026-11-14',
    status: 'DRAFT',
    extractionProvider: 'rule-based',
    sourceFilename: 'albaran.txt',
    warnings: [],
    createdAt: '2026-11-23T08:00:00Z',
    confirmedAt: null,
    confirmedBy: null,
    lines: [
      { id: 1, position: 1, supplierSku: 'W712/75', description: 'Filtro aceite Mann', quantity: 10, unitPrice: 6.4,
        matchedPartId: 7, matchedPartSku: 'W712/75', matchedPartName: 'Filtro de aceite Mann', matchMethod: 'SKU', matchConfidence: 1 },
      { id: 2, position: 2, supplierSku: 'P85020', description: 'Pastillas freno del. Bosch', quantity: 4, unitPrice: 28.9,
        matchedPartId: 9, matchedPartSku: 'BOSCH-BP1023', matchedPartName: 'Pastillas…', matchMethod: 'NAME', matchConfidence: 0.857 },
      { id: 3, position: 3, supplierSku: 'LDR-2045', description: 'Escobilla 600mm', quantity: 2, unitPrice: 9.15,
        matchedPartId: null, matchedPartSku: null, matchedPartName: null, matchMethod: 'NONE', matchConfidence: 0 },
    ],
    ...overrides,
  };
}

describe('DeliveryNoteReviewComponent', () => {
  let fixture: ComponentFixture<DeliveryNoteReviewComponent>;

  function render(note: DeliveryNote): HTMLElement {
    fixture.componentRef.setInput('note', note);
    fixture.componentRef.setInput('parts', parts);
    fixture.detectChanges();
    return fixture.nativeElement as HTMLElement;
  }

  beforeEach(() => {
    TestBed.configureTestingModule({
      imports: [DeliveryNoteReviewComponent],
      providers: [{ provide: LOCALE_ID, useValue: 'es-ES' }],
    });
    fixture = TestBed.createComponent(DeliveryNoteReviewComponent);
  });

  it('shows how each line was matched and how many need a human look', () => {
    const el = render(draft());

    const badges = Array.from(el.querySelectorAll('[data-test="match"]')).map((b) => b.textContent?.trim());
    expect(badges).toEqual(['Exact ref.', 'Similar name 86 %', 'New part']);
    expect(el.textContent).toContain('2 line(s) need a look');
    // 64,00 + 115,60 + 18,30
    expect(el.textContent).toContain('197,90');
  });

  it('emits an assignment when the reviewer picks another part or "create new part"', () => {
    const el = render(draft());
    const emitted: LineAssignment[] = [];
    fixture.componentInstance.assigned.subscribe((a) => emitted.push(a));

    const selects = el.querySelectorAll('select');
    selects[2].value = '7';
    selects[2].dispatchEvent(new Event('change'));
    selects[0].value = '';
    selects[0].dispatchEvent(new Event('change'));

    expect(emitted).toEqual([
      { lineId: 3, partId: 7 },
      { lineId: 1, partId: null },
    ]);
  });

  it('surfaces extraction warnings before confirmation', () => {
    const el = render(draft({ warnings: ['Lines add up to 197.90 but the taxable base on the document is 200.00'] }));

    expect(el.querySelector('[data-test="warnings"]')?.textContent).toContain('taxable base');
  });

  it('emits confirm from a draft and is read-only once booked', () => {
    let confirmed = 0;
    fixture.componentInstance.confirmed.subscribe(() => confirmed++);
    let el = render(draft());
    (el.querySelector('[data-test="confirm"]') as HTMLButtonElement).click();
    expect(confirmed).toBe(1);

    el = render(draft({ status: 'CONFIRMED', confirmedAt: '2026-11-23T09:00:00Z', confirmedBy: 'marta@garagedesk.dev' }));

    expect(el.querySelector('select')).toBeNull();
    expect(el.querySelector('[data-test="confirm"]')).toBeNull();
    expect(el.textContent).toContain('Booked by marta@garagedesk.dev');
  });
});
