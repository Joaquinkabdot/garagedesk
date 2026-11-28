import { HttpErrorResponse } from '@angular/common/http';
import { describeError } from './problem';

describe('describeError', () => {
  it('uses the problem detail sent by the API', () => {
    const error = new HttpErrorResponse({
      status: 409,
      error: { detail: 'All 3 service bays are taken in that time range', code: 'no-bay-available' },
    });
    expect(describeError(error)).toBe('All 3 service bays are taken in that time range');
  });

  it('lists field validation errors', () => {
    const error = new HttpErrorResponse({
      status: 400,
      error: { detail: 'Request validation failed', errors: { phone: 'must be a phone number', fullName: 'must not be blank' } },
    });
    expect(describeError(error)).toBe('phone: must be a phone number · fullName: must not be blank');
  });

  it('explains network failures and unknown errors', () => {
    expect(describeError(new HttpErrorResponse({ status: 0 }))).toContain('cannot be reached');
    expect(describeError(new HttpErrorResponse({ status: 500 }))).toBe('Request failed (500).');
    expect(describeError(new Error('boom'))).toContain('Something went wrong');
  });
});
