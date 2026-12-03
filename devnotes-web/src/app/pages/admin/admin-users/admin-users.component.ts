import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AvatarComponent } from '../../../shared/avatar/avatar.component';
import { IconComponent } from '../../../shared/icon/icon.component';

import {
  AdminUsersService,
  AdminUserDto,
  RoleName,
} from '../../../services/admin-users.service';

type UiUser = AdminUserDto & {
  saving?: boolean;
  deleting?: boolean;
  error?: string | null;
  ok?: string | null;
};

@Component({
  selector: 'app-admin-users',
  standalone: true,
  imports: [CommonModule, FormsModule, AvatarComponent, IconComponent],
  templateUrl: './admin-users.component.html',
  styleUrl: './admin-users.component.css',
})
export class AdminUsersComponent implements OnInit {
  users: UiUser[] = [];
  q = '';

  readonly allRoles: RoleName[] = ['USER', 'MODERATOR', 'ADMIN'];

  loading = false;
  globalError: string | null = null;

  constructor(private adminUsers: AdminUsersService) {}

  ngOnInit(): void {
    this.loadUsers();
  }

  loadUsers(): void {
    this.loading = true;
    this.globalError = null;

    this.adminUsers.getUsers({ q: this.q || undefined }).subscribe({
      next: (users) => {
        this.users = users.map(u => ({
          ...u,
          roles: Array.isArray(u.roles) ? u.roles : [],
          saving: false,
          deleting: false,
          error: null,
          ok: null,
        }));
        this.loading = false;
      },
      error: () => {
        this.globalError = 'Errore nel caricamento utenti.';
        this.loading = false;
      },
    });
  }

  roleLabel(role: RoleName): string {
    return { USER: 'Utente', MODERATOR: 'Moderatore', ADMIN: 'Admin' }[role] ?? role;
  }

  hasRole(user: UiUser, role: RoleName): boolean {
    return user.roles?.includes(role) ?? false;
  }

  toggleRole(user: UiUser, role: RoleName, checked: boolean): void {
    user.ok = null;
    user.error = null;

    const current = new Set<RoleName>(user.roles ?? []);
    if (checked) current.add(role);
    else current.delete(role);

    user.roles = Array.from(current);
  }

  saveRoles(user: UiUser): void {
    user.saving = true;
    user.ok = null;
    user.error = null;

    this.adminUsers.updateUserRoles(user.id, user.roles).subscribe({
      next: (updated) => {
        user.roles = updated.roles ?? user.roles;
        user.ok = 'Ruoli salvati.';
        user.saving = false;
      },
      error: (err) => {
        // Es. "Impossibile: questo è l'ultimo ADMIN."
        user.error = err?.error?.message || 'Errore nel salvataggio ruoli.';
        user.saving = false;
      },
    });
  }

  deleteUser(user: UiUser): void {
    user.ok = null;
    user.error = null;

    const sure = confirm(`Eliminare l'utente "${user.username}"?`);
    if (!sure) return;

    user.deleting = true;

    this.adminUsers.deleteUser(user.id).subscribe({
      next: () => {
        this.users = this.users.filter(u => u.id !== user.id);
      },
      error: (err) => {
        // Es. "Non puoi eliminare il tuo utente."
        user.error = err?.error?.message || 'Errore nell’eliminazione utente.';
        user.deleting = false;
      },
    });
  }
}