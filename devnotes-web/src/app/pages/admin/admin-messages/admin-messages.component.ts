import { CommonModule } from '@angular/common';
import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AvatarComponent } from '../../../shared/avatar/avatar.component';
import { IconComponent } from '../../../shared/icon/icon.component';
import { NavbarService } from '../../../services/navbar.service';

import {
  AdminMessagesService,
  CareerRequestDto,
} from '../../../services/admin-messages.service';

@Component({
  selector: 'app-admin-messages',
  standalone: true,
  imports: [CommonModule, FormsModule, AvatarComponent, IconComponent],
  templateUrl: './admin-messages.component.html',
  styleUrl: './admin-messages.component.css',
})
export class AdminMessagesComponent implements OnInit {
  private messagesService = inject(AdminMessagesService);
  private navbarService = inject(NavbarService);

  loading = false;
  error: string | null = null;

  q = '';
  items: CareerRequestDto[] = [];

  ngOnInit(): void {
    this.load();
  }

  load() {
    this.loading = true;
    this.error = null;

    this.messagesService.pending().subscribe({
      next: (data) => {
        this.items = data ?? [];
        this.loading = false;
      },
      error: () => {
        this.error = 'Errore nel caricamento delle richieste.';
        this.loading = false;
      },
    });
  }

  /** "ROLE_MODERATOR" → "Moderatore". */
  roleLabel(name: string | null | undefined): string {
    const role = (name ?? '').replace('ROLE_', '');
    return ({ MODERATOR: 'Moderatore', ADMIN: 'Admin', USER: 'Utente' } as Record<string, string>)[role] ?? role;
  }

  search() {
    const query = this.q.trim().toLowerCase();

    if (!query) {
      this.load();
      return;
    }

    this.items = this.items.filter((x) => {
      const u = x.user;
      return (
        (u?.username ?? '').toLowerCase().includes(query) ||
        (u?.email ?? '').toLowerCase().includes(query) ||
        (x.body ?? '').toLowerCase().includes(query) ||
        (x.role?.name ?? '').toLowerCase().includes(query)
      );
    });
  }

  accept(id: number) {
    this.messagesService.accept(id).subscribe({
      next: () => {
        this.load();
        this.messagesService.pendingCount().subscribe(count =>
          this.navbarService.setPendingCount(count)
        );
      },
      error: () =>
        this.error = "Errore durante l'accettazione della richiesta."
    });
  }

  reject(id: number) {
    this.messagesService.reject(id).subscribe({
      next: () => {
        this.load();
        this.messagesService.pendingCount().subscribe(count =>
          this.navbarService.setPendingCount(count)
        );
      },
      error: () =>
        this.error = "Errore durante il rifiuto della richiesta."
    });
  }
}