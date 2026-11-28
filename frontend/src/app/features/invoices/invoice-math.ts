/**
 * Client-side preview of the invoice totals, using the server's rules: each line rounded to cents
 * (half-up), VAT applied once on the subtotal. Amounts are handled as integer cents to avoid
 * binary floating-point drift. The server remains the source of truth for the issued invoice.
 */
export interface PreviewLine {
  quantity: number;
  unitPrice: number;
}

export interface Totals {
  subtotal: number;
  vat: number;
  total: number;
}

function roundHalfUpToCents(value: number): number {
  // Shift by a tiny epsilon so values like 1.005 (stored as 1.00499...) still round up.
  return Math.round((value + Number.EPSILON) * 100);
}

export function previewTotals(lines: PreviewLine[], vatRate: number): Totals {
  const subtotalCents = lines.reduce((sum, l) => sum + roundHalfUpToCents(l.quantity * l.unitPrice), 0);
  const vatCents = roundHalfUpToCents((subtotalCents * vatRate) / 100);
  return {
    subtotal: subtotalCents / 100,
    vat: vatCents / 100,
    total: (subtotalCents + vatCents) / 100,
  };
}
