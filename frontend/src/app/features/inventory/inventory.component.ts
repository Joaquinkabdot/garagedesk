import { CurrencyPipe, DecimalPipe } from '@angular/common';
import { Component, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ApiService } from '../../core/api.service';
import { Part } from '../../core/models';
import { describeError } from '../../core/problem';

@Component({
  selector: 'app-inventory',
  standalone: true,
  imports: [CurrencyPipe, DecimalPipe, FormsModule],
  template: `
    <div class="page-header">
      <div>
        <h1>Inventory</h1>
        <p>{{ parts().length }} parts · {{ lowStock() }} at or below minimum stock</p>
      </div>
      <div class="row">
        <label class="row" style="flex-direction: row; gap: 6px"><input type="checkbox" [(ngModel)]="onlyLow" /> Only low stock</label>
        <input style="width: 240px" [(ngModel)]="query" (ngModelChange)="load()" placeholder="Search SKU or name…" />
      </div>
    </div>
    @if (error()) { <div class="alert error">{{ error() }}</div> }
    <div class="card">
      <table>
        <thead>
          <tr><th>SKU</th><th>Name</th><th class="num">Stock</th><th class="num">Min.</th><th class="num">Cost</th><th class="num">Price</th><th class="num">Margin</th></tr>
        </thead>
        <tbody>
          @for (p of visible(); track p.id) {
            <tr>
              <td class="mono">{{ p.sku }}</td>
              <td>{{ p.name }}</td>
              <td class="num">
                {{ p.stockQuantity | number: '1.0-2' }}
                @if (p.lowStock) { <span class="badge warn">low</span> }
              </td>
              <td class="num muted">{{ p.minStock | number: '1.0-2' }}</td>
              <td class="num">{{ p.unitCost | currency: 'EUR' }}</td>
              <td class="num">{{ p.salePrice | currency: 'EUR' }}</td>
              <td class="num muted">{{ margin(p) | number: '1.0-0' }} %</td>
            </tr>
          } @empty {
            <tr><td colspan="7" class="empty">No parts.</td></tr>
          }
        </tbody>
      </table>
    </div>
  `,
})
export class InventoryComponent implements OnInit {
  private readonly api = inject(ApiService);
  protected readonly parts = signal<Part[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly lowStock = computed(() => this.parts().filter((p) => p.lowStock).length);
  protected query = '';
  protected onlyLow = false;

  ngOnInit(): void {
    this.load();
  }

  protected visible(): Part[] {
    return this.onlyLow ? this.parts().filter((p) => p.lowStock) : this.parts();
  }

  protected margin(p: Part): number {
    return p.salePrice > 0 ? ((p.salePrice - p.unitCost) / p.salePrice) * 100 : 0;
  }

  protected load(): void {
    this.api.parts(this.query).subscribe({
      next: (page) => this.parts.set(page.items),
      error: (e: unknown) => this.error.set(describeError(e)),
    });
  }
}
