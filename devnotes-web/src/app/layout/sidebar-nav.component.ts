import { Component, OnInit, inject, signal } from '@angular/core';
import { RouterLink, RouterLinkActive } from '@angular/router';

import { AuthService } from '../auth/auth.service';
import { AdminMessagesService } from '../services/admin-messages.service';
import { NavbarService } from '../services/navbar.service';
import { IconComponent } from '../shared/icon/icon.component';
import { LayoutService } from './layout.service';
import { SITE } from '../site';

/** Navigazione principale a sinistra, divisa in sezioni secondo il ruolo. */
@Component({
  selector: 'app-sidebar-nav',
  standalone: true,
  imports: [RouterLink, RouterLinkActive, IconComponent],
  templateUrl: './sidebar-nav.component.html',
  styleUrl: './sidebar-nav.component.css',
  host: { '[class.open]': 'layout.navOpen()' },
})
export class SidebarNavComponent implements OnInit {
  readonly site = SITE;
  readonly year = new Date().getFullYear();
  readonly auth = inject(AuthService);
  readonly layout = inject(LayoutService);
  private messagesService = inject(AdminMessagesService);
  private navbarService = inject(NavbarService);

  /** Richieste "diventa moderatore" in attesa (solo admin). */
  readonly pendingCount = signal(0);

  ngOnInit(): void {
    this.navbarService.pendingCount$.subscribe((c) => this.pendingCount.set(c));

    if (this.auth.hasRole('ADMIN')) {
      this.messagesService.pendingCount().subscribe({
        next: (count) => this.navbarService.setPendingCount(count),
        error: () => this.pendingCount.set(0),
      });
    }
  }

  canModerate(): boolean {
    return this.auth.hasAnyRole('MODERATOR', 'ADMIN');
  }
}
