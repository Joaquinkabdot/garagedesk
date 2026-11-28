import { previewTotals } from './invoice-math';

describe('previewTotals', () => {
  it('matches the backend rules: per-line rounding, VAT on the subtotal', () => {
    // Same case as the backend's InvoiceCalculatorTest.
    const totals = previewTotals(
      [
        { quantity: 1.5, unitPrice: 48 },
        { quantity: 1, unitPrice: 11.5 },
        { quantity: 0.333, unitPrice: 64 },
      ],
      0.21,
    );
    expect(totals).toEqual({ subtotal: 104.81, vat: 22.01, total: 126.82 });
  });

  it('rounds half cents up and is immune to binary float drift', () => {
    expect(previewTotals([{ quantity: 1, unitPrice: 0.5 }], 0.21).vat).toBe(0.11);
    expect(previewTotals([{ quantity: 3, unitPrice: 0.1 }], 0).subtotal).toBe(0.3);
    expect(previewTotals([{ quantity: 1, unitPrice: 1.005 }], 0).subtotal).toBe(1.01);
  });

  it('is zero for an empty draft', () => {
    expect(previewTotals([], 0.21)).toEqual({ subtotal: 0, vat: 0, total: 0 });
  });
});
