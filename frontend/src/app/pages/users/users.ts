import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { firstValueFrom } from 'rxjs';
import { InventoryApi } from '../../core/inventory-api.service';
import { errorMessage } from '../../core/format';
import { UserAccount } from '../../core/models';
import { Modal } from '../../shared/modal';

@Component({
  selector: 'app-users',
  imports: [FormsModule, Modal],
  templateUrl: './users.html',
})
export class Users {
  protected readonly users = signal<UserAccount[]>([]);
  protected readonly username = signal('');
  protected readonly password = signal('');
  protected readonly role = signal('ASSET_OFFICER');
  protected readonly error = signal<string | null>(null);
  protected readonly message = signal<string | null>(null);
  protected readonly showCreate = signal(false);
  private readonly api = inject(InventoryApi);

  constructor() {
    void this.load();
  }

  protected async load(): Promise<void> {
    try {
      this.users.set(await firstValueFrom(this.api.users()));
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not load users.'));
    }
  }

  protected async create(): Promise<void> {
    this.error.set(null);
    this.message.set(null);
    try {
      await firstValueFrom(
        this.api.createUser({ username: this.username().trim(), password: this.password(), role: this.role() }),
      );
      this.username.set('');
      this.password.set('');
      this.message.set('User account created.');
      this.showCreate.set(false);
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not create the user.'));
    }
  }

  protected async toggle(user: UserAccount): Promise<void> {
    this.error.set(null);
    try {
      await firstValueFrom(this.api.updateUser(user.id, { role: user.role, active: !user.active }));
      await this.load();
    } catch (err) {
      this.error.set(errorMessage(err, 'Could not update the user.'));
    }
  }
}
