import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { InventoryApi } from '../../core/inventory-api.service';
import { printBarcodeLabels } from '../../core/barcode';
import { ASSET_CATEGORIES, categoryLabel, errorMessage, formatDate, formatWhen, formFactorLabel, statusLabel, statusTone } from '../../core/format';
import { Asset, Assignment, Department, DirectoryEmployee, LifecycleEvent, Location, MaintenanceRecord } from '../../core/models';
import { BarcodeView } from '../../shared/barcode-view';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-asset-detail',
  imports: [FormsModule, RouterLink, Modal, BarcodeView],
  templateUrl: './asset-detail.html',
})
export class AssetDetail {
  protected readonly asset = signal<Asset | null>(null);
  protected readonly history = signal<Assignment[]>([]);
  protected readonly timeline = signal<LifecycleEvent[]>([]);
  protected readonly repairs = signal<MaintenanceRecord[]>([]);
  protected readonly locations = signal<Location[]>([]);
  protected readonly employees = signal<DirectoryEmployee[]>([]);
  protected readonly employeeQuery = signal('');
  protected readonly departments = signal<Department[]>([]);
  protected readonly categories = ASSET_CATEGORIES;
  protected readonly employeeNo = signal('');
  protected readonly reason = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly categoryLabel = categoryLabel;
  protected readonly statusLabel = statusLabel;
  protected readonly statusTone = statusTone;
  protected readonly formatWhen = formatWhen;
  protected readonly formatDate = formatDate;
  protected readonly formFactorLabel = formFactorLabel;
  protected readonly showEdit = signal(false);
  protected readonly saving = signal(false);
  protected readonly showUnretire = signal(false);
  protected readonly unretireStatus = signal('IN_SERVICE');
  protected readonly showAssign = signal(false);
  protected readonly showRelease = signal(false);
  protected readonly showRetire = signal(false);
  protected readonly showRepair = signal(false);
  protected readonly repairKind = signal('CORRECTIVE');
  protected readonly repairSummary = signal('');
  protected readonly disposalMethod = signal('SCRAP');

  protected readonly assetTag = signal('');
  protected readonly description = signal('');
  protected readonly category = signal('COMPUTER');
  protected readonly departmentId = signal('');
  protected readonly locationId = signal('');
  protected readonly status = signal('IN_SERVICE');
  protected readonly vendor = signal('');
  protected readonly warrantyEnd = signal('');
  protected readonly usefulLifeYears = signal('');
  protected readonly brand = signal('');
  protected readonly model = signal('');
  protected readonly serialNumber = signal('');
  protected readonly acquiredOn = signal('');
  protected readonly notes = signal('');
  protected readonly formFactor = signal('DESKTOP');
  protected readonly processor = signal('');
  protected readonly memory = signal('');
  protected readonly storage = signal('');
  protected readonly operatingSystem = signal('');
  protected readonly hostname = signal('');
  protected readonly macAddress = signal('');
  protected readonly includesMouse = signal(false);
  protected readonly includesKeyboard = signal(false);
  protected readonly includesMonitor = signal(false);
  protected readonly deletePrompt = signal<string | null>(null);
  private readonly linkedBase = signal('');
  private readonly linkedMouse = signal(false);
  private readonly linkedKeyboard = signal(false);
  private readonly linkedMonitor = signal(false);
  private readonly acceptedRemoval = signal<string[]>([]);
  private pendingApply: (() => void) | null = null;

  protected readonly auth = inject(AuthService);
  private readonly api = inject(InventoryApi);
  private readonly route = inject(ActivatedRoute);

  constructor() {
    this.api.departments().subscribe({
      next: (departments) => this.departments.set(departments),
      error: () => undefined,
    });
    this.api.locations().subscribe({
      next: (locations) => this.locations.set(locations),
      error: () => undefined,
    });
    void this.load(this.route.snapshot.paramMap.get('id') ?? '');
  }

  protected async openEdit(): Promise<void> {
    const asset = this.asset();
    if (!asset) {
      return;
    }
    this.assetTag.set(asset.assetTag);
    this.description.set(asset.description);
    this.category.set(asset.category);
    this.departmentId.set(asset.departmentId);
    this.locationId.set(asset.locationId ?? '');
    this.status.set(asset.status);
    this.vendor.set(asset.vendor ?? '');
    this.warrantyEnd.set(asset.warrantyEnd ?? '');
    this.usefulLifeYears.set(asset.usefulLifeYears ? String(asset.usefulLifeYears) : '');
    this.brand.set(asset.brand ?? '');
    this.model.set(asset.model ?? '');
    this.serialNumber.set(asset.serialNumber ?? '');
    this.acquiredOn.set(asset.acquiredOn ?? '');
    this.notes.set(asset.notes ?? '');
    this.formFactor.set(asset.specification?.formFactor ?? 'DESKTOP');
    this.processor.set(asset.specification?.processor ?? '');
    this.memory.set(asset.specification?.memory ?? '');
    this.storage.set(asset.specification?.storage ?? '');
    this.operatingSystem.set(asset.specification?.operatingSystem ?? '');
    this.hostname.set(asset.specification?.hostname ?? '');
    this.macAddress.set(asset.specification?.macAddress ?? '');
    const included = await this.includedPeripherals(asset.assetTag);
    this.linkedBase.set(asset.assetTag);
    this.linkedMouse.set(included.mouse);
    this.linkedKeyboard.set(included.keyboard);
    this.linkedMonitor.set(included.monitor);
    this.acceptedRemoval.set([]);
    this.deletePrompt.set(null);
    this.pendingApply = null;
    this.includesMouse.set(included.mouse);
    this.includesKeyboard.set(included.keyboard);
    this.includesMonitor.set(included.monitor);
    this.error.set(null);
    this.showEdit.set(true);
  }

  protected closeEdit(): void {
    this.deletePrompt.set(null);
    this.pendingApply = null;
    this.showEdit.set(false);
  }

  private async includedPeripherals(tag: string): Promise<{ mouse: boolean; keyboard: boolean; monitor: boolean }> {
    const none = { mouse: false, keyboard: false, monitor: false };
    try {
      const page = await firstValueFrom(this.api.assets({ q: tag }));
      const categories = new Map(page.records.map((row) => [row.assetTag.toLowerCase(), row.category]));
      const base = tag.toLowerCase();
      return {
        mouse: categories.get(`${base}-m`) === 'MOUSE',
        keyboard: categories.get(`${base}-k`) === 'KEYBOARD',
        monitor: categories.get(`${base}-mon`) === 'MONITOR',
      };
    } catch {
      return none;
    }
  }

  protected onCategory(value: string): void {
    if (value !== 'COMPUTER' && this.category() === 'COMPUTER') {
      const tags = this.checkedLinkedTags();
      if (tags.length) {
        this.askDelete(tags, () => {
          this.category.set(value);
          this.includesMouse.set(false);
          this.includesKeyboard.set(false);
          this.includesMonitor.set(false);
        });
        return;
      }
    }
    this.category.set(value);
    if (value === 'COMPUTER' && !this.formFactor()) {
      this.formFactor.set('DESKTOP');
    }
  }

  protected printLabel(): void {
    const item = this.asset();
    if (!item) {
      return;
    }
    try {
      printBarcodeLabels([{
        assetTag: item.assetTag,
        description: item.description,
        departmentName: item.departmentName,
      }]);
    } catch (err) {
      this.error.set(err instanceof Error ? err.message : 'Could not print the barcode.');
    }
  }

  protected onFormFactor(value: string): void {
    if (value === 'AIO' && this.formFactor() !== 'AIO' && this.includesMonitor() && this.linkedMonitor()) {
      this.askDelete([`${this.linkedBase()}-MON`], () => {
        this.formFactor.set('AIO');
        this.includesMonitor.set(false);
      });
      return;
    }
    this.formFactor.set(value);
  }

  protected onMouseToggle(event: Event): void {
    this.onPeripheralToggle(event, this.linkedMouse(), `${this.linkedBase()}-M`, (checked) => this.includesMouse.set(checked));
  }

  protected onKeyboardToggle(event: Event): void {
    this.onPeripheralToggle(event, this.linkedKeyboard(), `${this.linkedBase()}-K`, (checked) => this.includesKeyboard.set(checked));
  }

  protected onMonitorToggle(event: Event): void {
    this.onPeripheralToggle(event, this.linkedMonitor(), `${this.linkedBase()}-MON`, (checked) => this.includesMonitor.set(checked));
  }

  protected confirmDelete(): void {
    const apply = this.pendingApply;
    this.pendingApply = null;
    this.deletePrompt.set(null);
    apply?.();
  }

  protected keepLinked(): void {
    this.pendingApply = null;
    this.deletePrompt.set(null);
  }

  private onPeripheralToggle(event: Event, linked: boolean, tag: string, setChecked: (checked: boolean) => void): void {
    const input = event.target as HTMLInputElement;
    if (!input.checked && linked) {
      input.checked = true;
      this.askDelete([tag], () => setChecked(false));
      return;
    }
    setChecked(input.checked);
  }

  private checkedLinkedTags(): string[] {
    const base = this.linkedBase();
    const tags: string[] = [];
    if (this.includesMouse() && this.linkedMouse()) {
      tags.push(`${base}-M`);
    }
    if (this.includesKeyboard() && this.linkedKeyboard()) {
      tags.push(`${base}-K`);
    }
    if (this.includesMonitor() && this.linkedMonitor() && this.formFactor() !== 'AIO') {
      tags.push(`${base}-MON`);
    }
    return tags;
  }

  private askDelete(tags: string[], apply: () => void): void {
    const fresh = tags.filter((tag) => !this.acceptedRemoval().includes(tag));
    if (!fresh.length) {
      apply();
      return;
    }
    this.pendingApply = () => {
      this.acceptedRemoval.update((current) => [...current, ...fresh]);
      apply();
    };
    this.deletePrompt.set(fresh.length === 1
      ? `Asset ${fresh[0]} will be deleted.`
      : `Assets ${fresh.join(', ')} will be deleted.`);
    queueMicrotask(() => document.querySelector('.delete-prompt')?.scrollIntoView({ block: 'nearest' }));
  }

  protected async saveEdit(): Promise<void> {
    const asset = this.asset();
    if (!asset) {
      return;
    }
    this.error.set(null);
    this.message.set(null);
    this.saving.set(true);
    const body: Record<string, unknown> = {
      assetTag: this.assetTag().trim(),
      category: this.category(),
      description: this.description().trim(),
      brand: this.brand().trim() || null,
      model: this.model().trim() || null,
      serialNumber: this.serialNumber().trim() || null,
      departmentId: this.departmentId(),
      locationId: this.locationId() || null,
      status: this.status(),
      vendor: this.vendor().trim() || null,
      warrantyEnd: this.warrantyEnd() || null,
      usefulLifeYears: this.usefulLifeYears() ? Number(this.usefulLifeYears()) : null,
      acquiredOn: this.acquiredOn() || null,
      notes: this.notes().trim() || null,
    };
    const computer = this.category() === 'COMPUTER';
    const allInOne = this.formFactor() === 'AIO';
    const includeMouse = computer && this.includesMouse();
    const includeKeyboard = computer && this.includesKeyboard();
    const includeMonitor = computer && !allInOne && this.includesMonitor();
    body['includeMouse'] = includeMouse;
    body['includeKeyboard'] = includeKeyboard;
    body['includeMonitor'] = includeMonitor;
    if (computer) {
      body['specification'] = {
        formFactor: this.formFactor(),
        processor: this.processor().trim() || null,
        memory: this.memory().trim() || null,
        storage: this.storage().trim() || null,
        operatingSystem: this.operatingSystem().trim() || null,
        hostname: this.hostname().trim() || null,
        macAddress: this.macAddress().trim() || null,
      };
    }
    const base = this.linkedBase();
    const removed = [
      this.linkedMouse() && !includeMouse ? `${base}-M` : '',
      this.linkedKeyboard() && !includeKeyboard ? `${base}-K` : '',
      this.linkedMonitor() && !includeMonitor ? `${base}-MON` : '',
    ].filter((tag) => tag);
    const unconfirmed = removed.filter((tag) => !this.acceptedRemoval().includes(tag));
    if (unconfirmed.length) {
      this.saving.set(false);
      this.askDelete(unconfirmed, () => {
        if (!includeMouse) {
          this.includesMouse.set(false);
        }
        if (!includeKeyboard) {
          this.includesKeyboard.set(false);
        }
        if (!includeMonitor) {
          this.includesMonitor.set(false);
        }
        void this.saveEdit();
      });
      return;
    }
    const added = [
      includeMouse && !this.linkedMouse() ? `${body['assetTag']}-M` : '',
      includeKeyboard && !this.linkedKeyboard() ? `${body['assetTag']}-K` : '',
      includeMonitor && !this.linkedMonitor() ? `${body['assetTag']}-MON` : '',
    ].filter((tag) => tag);
    try {
      await firstValueFrom(this.api.updateAsset(asset.id, body));
      const notes = [
        added.length ? `Also added ${added.join(', ')}.` : '',
        removed.length ? `Removed ${removed.join(', ')}.` : '',
      ].filter((note) => note);
      this.message.set(notes.length ? `Asset updated. ${notes.join(' ')}` : 'Asset updated.');
      this.showEdit.set(false);
      await this.load(asset.id);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not update the asset.'));
    } finally {
      this.saving.set(false);
    }
  }

  protected async unretire(): Promise<void> {
    const asset = this.asset();
    if (!asset) {
      return;
    }
    this.error.set(null);
    this.message.set(null);
    this.saving.set(true);
    try {
      await firstValueFrom(this.api.unretireAsset(asset.id, this.unretireStatus()));
      this.message.set('Asset restored to inventory. The previous accountability stays closed.');
      this.showUnretire.set(false);
      await this.load(asset.id);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not unretire the asset.'));
    } finally {
      this.saving.set(false);
    }
  }

  protected openAssign(): void {
    this.error.set(null);
    this.employeeNo.set('');
    this.employeeQuery.set('');
    this.showAssign.set(true);
    void this.loadEmployees();
  }

  protected async loadEmployees(): Promise<void> {
    try {
      this.employees.set(await firstValueFrom(this.api.directoryEmployees(this.employeeQuery())));
    } catch (err) {
      this.employees.set([]);
      this.error.set(errorMessage(err, 'Employee records are unavailable. Assignment cannot be completed right now.'));
    }
  }

  protected async assign(): Promise<void> {
    const asset = this.asset();
    if (!asset || !this.employeeNo()) {
      return;
    }
    this.error.set(null);
    try {
      await firstValueFrom(this.api.assign(asset.id, this.employeeNo(), this.reason()));
      this.message.set('Assignment recorded. The asset department now follows the employee.');
      this.showAssign.set(false);
      await this.load(asset.id);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not assign the asset.'));
    }
  }

  protected async releaseActive(): Promise<void> {
    const current = this.history().find((row) => row.active);
    if (!current) {
      return;
    }
    await this.release(current);
  }

  protected async release(assignment: Assignment): Promise<void> {
    this.error.set(null);
    try {
      await firstValueFrom(this.api.release(assignment.id, this.reason()));
      this.message.set('Accountability released. The assignment history remains.');
      this.showRelease.set(false);
      const asset = this.asset();
      if (asset) {
        await this.load(asset.id);
      }
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not release the asset.'));
    }
  }

  protected async retire(): Promise<void> {
    const asset = this.asset();
    if (!asset) {
      return;
    }
    this.error.set(null);
    try {
      await firstValueFrom(this.api.requestDisposal(asset.id, {
        reason: this.reason() || 'Disposal requested',
        method: this.disposalMethod(),
      }));
      this.message.set('Disposal requested. A super administrator must approve and complete it.');
      this.showRetire.set(false);
      await this.load(asset.id);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not retire the asset.'));
    }
  }

  protected async openRepair(): Promise<void> {
    const asset = this.asset();
    if (!asset || !this.repairSummary().trim()) {
      return;
    }
    this.error.set(null);
    try {
      await firstValueFrom(this.api.openMaintenance({
        assetId: asset.id,
        kind: this.repairKind(),
        summary: this.repairSummary().trim(),
      }));
      this.message.set('Maintenance opened. The asset is in repair.');
      this.showRepair.set(false);
      this.repairSummary.set('');
      await this.load(asset.id);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not open maintenance.'));
    }
  }

  protected async closeRepair(record: MaintenanceRecord): Promise<void> {
    this.error.set(null);
    try {
      await firstValueFrom(this.api.updateMaintenance(record.id, { status: 'COMPLETED' }));
      this.message.set('Maintenance completed. The previous status was restored.');
      const asset = this.asset();
      if (asset) {
        await this.load(asset.id);
      }
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not complete maintenance.'));
    }
  }

  private async load(id: string): Promise<void> {
    if (!id) {
      return;
    }
    try {
      const [asset, history, timeline, repairs] = await Promise.all([
        firstValueFrom(this.api.asset(id)),
        firstValueFrom(this.api.assignments(id)),
        firstValueFrom(this.api.lifecycle(id)),
        firstValueFrom(this.api.assetMaintenance(id)),
      ]);
      this.asset.set(asset);
      this.history.set(history);
      this.timeline.set(timeline);
      this.repairs.set(repairs);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load the asset.'));
    }
  }
}
