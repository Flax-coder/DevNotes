import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';
import { FormsModule } from '@angular/forms';

import { AuthService } from '../auth/auth.service';
import { AdminMessagesService } from '../services/admin-messages.service';

@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink, RouterLinkActive],
  templateUrl: './navbar.component.html',
  styleUrl: './navbar.component.css',
})
export class NavbarComponent implements OnInit {
  auth = inject(AuthService);
  private router = inject(Router);
  private messagesService = inject(AdminMessagesService);

  pendingCount = 0;

  // search
  q = '';

  ngOnInit() {
    this.loadCounter();
  }

  loadCounter() {
    if (!this.auth.hasRole('ADMIN')) {
      this.pendingCount = 0;
      return;
    }

    this.messagesService.pendingCount().subscribe({
      next: (count) => (this.pendingCount = count),
      error: () => (this.pendingCount = 0),
    });
  }

  goSearch() {
    const query = this.q.trim();
    if (!query) {
      // se vuoi: naviga a search senza query o non fare nulla
      this.router.navigateByUrl('/search');
      return;
    }
    this.router.navigate(['/search'], { queryParams: { q: query } });
  }

  logout() {
    this.auth.logout();
    this.router.navigateByUrl('/');
  }

  isWriterOrAdmin(): boolean {
    return this.auth.hasAnyRole('WRITER', 'ADMIN');
  }

  isRevisorOrAdmin(): boolean {
    return this.auth.hasAnyRole('REVISOR', 'ADMIN');
  }
}
