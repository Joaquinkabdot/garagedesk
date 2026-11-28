import { Component, computed, input } from '@angular/core';
import { AppointmentStatus } from '../core/models';

const STYLES: Record<AppointmentStatus, { label: string; tone: string }> = {
  SCHEDULED: { label: 'Scheduled', tone: 'info' },
  IN_PROGRESS: { label: 'In progress', tone: 'warn' },
  COMPLETED: { label: 'Completed', tone: 'ok' },
  CANCELLED: { label: 'Cancelled', tone: '' },
};

@Component({
  selector: 'app-status-badge',
  standalone: true,
  template: `<span class="badge {{ style().tone }}">{{ style().label }}</span>`,
})
export class StatusBadgeComponent {
  readonly status = input.required<AppointmentStatus>();
  protected readonly style = computed(() => STYLES[this.status()]);
}
