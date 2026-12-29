import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { AuthService } from '../../core/auth/auth.service';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage } from '../../core/format';
import { Department } from '../../core/models';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-departments',
  imports: [FormsModule, Modal],
  templateUrl: './departments.html',
})
export class Departments {
  protected readonly auth = inject(AuthService);
  protected readonly departments = signal<Department[]>([]);
  protected readonly code = signal('');
  protected readonly name = signal('');
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly showCreate = signal(false);
  private readonly api = inject(InventoryApi);

  constructor() {
    void this.load();
  }

  protected async load(): Promise<void> {
    try {
      this.departments.set(await firstValueFrom(this.api.departments()));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load departments.'));
    }
  }

  protected async create(): Promise<void> {
    this.error.set(null);
    this.message.set(null);
    try {
      await firstValueFrom(this.api.createDepartment({ code: this.code().trim(), name: this.name().trim() }));
      this.code.set('');
      this.name.set('');
      this.message.set('Department created.');
      this.showCreate.set(false);
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not create the department.'));
    }
  }

  protected async toggle(department: Department): Promise<void> {
    this.error.set(null);
    try {
      await firstValueFrom(
        this.api.updateDepartment(department.id, { name: department.name, active: !department.active }),
      );
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not update the department.'));
    }
  }
}
