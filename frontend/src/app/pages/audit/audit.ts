import { Component, inject, signal } from '@angular/core';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage, formatWhen } from '../../core/format';
import { AuditLog } from '../../core/models';

@Component({
  selector: 'app-audit',
  templateUrl: './audit.html',
})
export class Audit {
  protected readonly logs = signal<AuditLog[]>([]);
  protected readonly error = signal<string | null>(null);
  protected readonly formatWhen = formatWhen;
  private readonly api = inject(InventoryApi);

  constructor() {
    this.api.auditLogs().subscribe({
      next: (page) => this.logs.set(page.records),
      error: (err) => this.error.set(errorMessage(err, 'Could not load the audit log.')),
    });
  }
}
