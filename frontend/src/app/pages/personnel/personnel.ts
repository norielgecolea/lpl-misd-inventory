import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { InventoryApi } from '../../core/inventory-api.service';
import { categoryLabel, errorMessage, formatWhen } from '../../core/format';
import { Asset, Department, DepartmentAccountability, EmployeeAccountability, Personnel } from '../../core/models';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-personnel',
  imports: [FormsModule, Modal, RouterLink],
  templateUrl: './personnel.html',
})
export class PersonnelPage {
  protected readonly auth = inject(AuthService);
  protected readonly people = signal<Personnel[]>([]);
  protected readonly departments = signal<Department[]>([]);
  protected readonly query = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly employeeNo = signal('');
  protected readonly name = signal('');
  protected readonly departmentId = signal('');
  protected readonly position = signal('');
  protected readonly email = signal('');
  protected readonly showCreate = signal(false);
  protected readonly showImport = signal(false);
  protected readonly employeeView = signal<EmployeeAccountability | null>(null);
  protected readonly departmentView = signal<DepartmentAccountability | null>(null);
  protected readonly modalError = signal<string | null>(null);
  protected readonly modalMessage = signal<string | null>(null);
  protected readonly assetQuery = signal('');
  protected readonly assetChoices = signal<Asset[]>([]);
  protected readonly assetId = signal('');
  protected readonly assigning = signal(false);
  protected readonly categoryLabel = categoryLabel;
  protected readonly formatWhen = formatWhen;

  private readonly api = inject(InventoryApi);

  constructor() {
    if (this.auth.isAdmin()) {
      this.api.departments().subscribe({
        next: (departments) => this.departments.set(departments),
        error: () => undefined,
      });
    }
    void this.load();
  }

  protected async load(): Promise<void> {
    this.error.set(null);
    try {
      const page = await firstValueFrom(this.api.personnel(this.query()));
      this.people.set(page.records);
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load employees.'));
    }
  }

  protected async openEmployee(person: Personnel): Promise<void> {
    this.departmentView.set(null);
    this.modalError.set(null);
    this.modalMessage.set(null);
    this.assetQuery.set('');
    this.assetChoices.set([]);
    this.assetId.set('');
    try {
      this.employeeView.set(await firstValueFrom(this.api.employeeAssets(person.id)));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load this employee’s assets.'));
    }
  }

  protected async openEmployeeById(personnelId: string): Promise<void> {
    const person = this.people().find((row) => row.id === personnelId);
    if (person) {
      await this.openEmployee(person);
      return;
    }
    this.departmentView.set(null);
    this.modalError.set(null);
    this.modalMessage.set(null);
    try {
      this.employeeView.set(await firstValueFrom(this.api.employeeAssets(personnelId)));
    } catch (err) {
      this.modalError.set(errorMessage(err, 'Could not load this employee’s assets.'));
    }
  }

  protected async openDepartment(person: Personnel): Promise<void> {
    if (!person.departmentId) {
      return;
    }
    this.employeeView.set(null);
    this.modalError.set(null);
    this.modalMessage.set(null);
    try {
      this.departmentView.set(await firstValueFrom(this.api.departmentAssets(person.departmentId)));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load this department.'));
    }
  }

  protected closeEmployee(): void {
    this.employeeView.set(null);
    this.modalError.set(null);
    this.modalMessage.set(null);
  }

  protected closeDepartment(): void {
    this.departmentView.set(null);
  }

  protected async searchAssets(): Promise<void> {
    this.modalError.set(null);
    try {
      const page = await firstValueFrom(this.api.assets({ q: this.assetQuery().trim() }));
      this.assetChoices.set(page.records.filter((asset) => asset.status !== 'DISPOSED' && asset.status !== 'PENDING_DISPOSAL' && asset.status !== 'LOST' && asset.status !== 'IN_REPAIR'));
      this.assetId.set('');
    } catch (err) {
      this.modalError.set(errorMessage(err, 'Could not load assets.'));
    }
  }

  protected async assignAsset(): Promise<void> {
    const view = this.employeeView();
    if (!view || !this.assetId()) {
      return;
    }
    this.modalError.set(null);
    this.modalMessage.set(null);
    this.assigning.set(true);
    try {
      await firstValueFrom(this.api.assignToEmployee(this.assetId(), view.personnelId));
      this.employeeView.set(await firstValueFrom(this.api.employeeAssets(view.personnelId)));
      this.assetId.set('');
      this.modalMessage.set('Asset assigned. The asset department now follows this employee.');
    } catch (err) {
      this.modalError.set(errorMessage(err, 'Could not assign the asset.'));
    } finally {
      this.assigning.set(false);
    }
  }

  protected async create(): Promise<void> {
    this.error.set(null);
    this.message.set(null);
    try {
      await firstValueFrom(
        this.api.createPersonnel({
          employeeNo: this.employeeNo().trim(),
          name: this.name().trim(),
          departmentId: this.departmentId() || null,
          position: this.position().trim() || null,
          lpuEmail: this.email().trim() || null,
          active: true,
        }),
      );
      this.employeeNo.set('');
      this.name.set('');
      this.message.set('Local employee record created. It is not an HR record.');
      this.showCreate.set(false);
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not create the employee record.'));
    }
  }

  protected async importFile(event: Event): Promise<void> {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) {
      return;
    }
    this.error.set(null);
    try {
      const result = await firstValueFrom(this.api.importPersonnel(file));
      this.message.set(
        `Import finished. Created ${result.created}, updated ${result.updated}, duplicates ${result.duplicates}.`,
      );
      this.showImport.set(false);
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not import the file.'));
    } finally {
      input.value = '';
    }
  }

  protected async sync(): Promise<void> {
    this.error.set(null);
    try {
      const result = await firstValueFrom(this.api.syncPersonnel());
      this.message.set(
        `Directory sync applied ${result.employeesApplied} employees, ${result.deletionsApplied} deletions, ${result.departmentsSynced} new departments.`,
      );
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not reach the employee directory.'));
    }
  }
}
