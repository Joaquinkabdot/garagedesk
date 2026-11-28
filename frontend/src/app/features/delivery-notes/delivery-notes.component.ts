import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { Component, OnInit, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { Observable } from 'rxjs';
import { ApiService } from '../../core/api.service';
import { AiStatus, DeliveryNote, DeliveryNoteSummary, Part } from '../../core/models';
import { describeError } from '../../core/problem';
import { DeliveryNoteReviewComponent, LineAssignment } from './delivery-note-review.component';

@Component({
  selector: 'app-delivery-notes',
  standalone: true,
  imports: [DatePipe, FormsModule, DeliveryNoteReviewComponent],
  template: `
    <div class="page-header">
      <div>
        <h1>Delivery notes</h1>
        <p>Upload a supplier albarán, review what was read and how it matches the catalogue, then book it into stock.</p>
      </div>
      @if (ai(); as status) {
        <span class="badge" [class.ok]="status.readsImagesAndPdfs" data-test="ai-status">
          {{ status.readsImagesAndPdfs ? 'AI: ' + status.provider + ' · photos, PDFs and text' : 'Offline parser · text only' }}
        </span>
      }
    </div>

    <!-- While a note is open the review table gets the full width and the history moves below. -->
    <div class="grid" [class.two]="!note()">
      <div class="stack">
        @if (error()) { <div class="alert error" role="alert">{{ error() }}</div> }
        @if (note(); as n) {
          <app-delivery-note-review [note]="n" [parts]="parts()" (assigned)="assign(n, $event)"
                                    (confirmed)="confirm(n)" (discarded)="discard(n)" />
        } @else {
          <div class="card stack">
            <h2>New delivery note</h2>
            <label>Photo, PDF or text file
              <input type="file" accept=".txt,.csv,text/plain,image/jpeg,image/png,image/webp,application/pdf"
                     (change)="upload($any($event.target).files)" [disabled]="busy()" />
            </label>
            @if (ai() && !ai()!.readsImagesAndPdfs) {
              <small class="muted">No API key configured: the offline parser reads text notes only.
                Set <span class="mono">ANTHROPIC_API_KEY</span> to read photos and PDFs with Claude.</small>
            }
            <div class="row"><span class="muted">…or paste the text (e.g. from a scanner's OCR)</span><span class="spacer"></span>
              <button class="ghost" type="button" (click)="loadSample()">Load sample albarán</button></div>
            <textarea [(ngModel)]="text" placeholder="Paste delivery note text"></textarea>
            <button (click)="submitText()" [disabled]="busy() || !text.trim()">{{ busy() ? 'Reading…' : 'Read delivery note' }}</button>
          </div>
        }
      </div>

      <div class="card">
        <div class="row"><h2 style="margin: 0">Recent</h2><span class="spacer"></span>
          @if (note()) { <button class="small secondary" (click)="note.set(null)">New</button> }</div>
        <table>
          <tbody>
            @for (s of history(); track s.id) {
              <tr class="clickable" [class.selected]="note()?.id === s.id" (click)="open(s.id)">
                <td>{{ s.supplierName ?? 'Unknown' }}<br /><span class="muted mono">{{ s.noteNumber ?? '—' }}</span></td>
                <td class="muted">{{ s.createdAt | date: 'dd/MM HH:mm' }}</td>
                <td><span class="badge" [class.ok]="s.status === 'CONFIRMED'">{{ s.status === 'CONFIRMED' ? 'Booked' : 'Draft' }}</span></td>
              </tr>
            } @empty {
              <tr><td class="empty">Nothing received yet.</td></tr>
            }
          </tbody>
        </table>
      </div>
    </div>
  `,
})
export class DeliveryNotesComponent implements OnInit {
  private readonly api = inject(ApiService);
  private readonly http = inject(HttpClient);

  protected readonly ai = signal<AiStatus | null>(null);
  protected readonly note = signal<DeliveryNote | null>(null);
  protected readonly history = signal<DeliveryNoteSummary[]>([]);
  protected readonly parts = signal<Part[]>([]);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);
  protected text = '';

  ngOnInit(): void {
    this.api.aiStatus().subscribe((s) => this.ai.set(s));
    this.api.parts().subscribe((page) => this.parts.set(page.items));
    this.loadHistory();
  }

  protected loadSample(): void {
    this.http.get('samples/albaran-recambios-la-mancha.txt', { responseType: 'text' }).subscribe((t) => (this.text = t));
  }

  protected upload(files: FileList | null): void {
    const file = files?.item(0);
    if (file) {
      this.run(this.api.uploadDeliveryNote(file));
    }
  }

  protected submitText(): void {
    this.run(this.api.submitDeliveryNoteText(this.text));
  }

  protected open(id: number): void {
    this.error.set(null);
    this.api.deliveryNote(id).subscribe({
      next: (n) => this.note.set(n),
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }

  protected assign(note: DeliveryNote, change: LineAssignment): void {
    this.api.assignLine(note.id, change.lineId, change.partId).subscribe({
      next: (n) => this.note.set(n),
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }

  protected confirm(note: DeliveryNote): void {
    this.run(this.api.confirmDeliveryNote(note.id), () => {
      this.api.parts().subscribe((page) => this.parts.set(page.items));
    });
  }

  protected discard(note: DeliveryNote): void {
    this.api.discardDeliveryNote(note.id).subscribe({
      next: () => {
        this.note.set(null);
        this.loadHistory();
      },
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }

  private run(request: Observable<DeliveryNote>, after?: () => void): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (n) => {
        this.note.set(n);
        this.text = '';
        this.busy.set(false);
        this.loadHistory();
        after?.();
      },
      error: (e: unknown) => {
        this.error.set(describeError(e));
        this.busy.set(false);
      },
    });
  }

  private loadHistory(): void {
    this.api.deliveryNotes().subscribe((page) => this.history.set(page.items));
  }
}
