import { HttpErrorResponse } from '@angular/common/http';
import { Problem } from './models';

/** Turns any HTTP failure into one sentence a receptionist can act on. */
export function describeError(error: unknown): string {
  if (!(error instanceof HttpErrorResponse)) {
    return 'Something went wrong. Please try again.';
  }
  if (error.status === 0) {
    return 'The server cannot be reached. Check your connection.';
  }
  const problem = (error.error ?? {}) as Problem;
  if (problem.errors && Object.keys(problem.errors).length > 0) {
    return Object.entries(problem.errors)
      .map(([field, message]) => `${field}: ${message}`)
      .join(' · ');
  }
  return problem.detail ?? problem.title ?? `Request failed (${error.status}).`;
}
