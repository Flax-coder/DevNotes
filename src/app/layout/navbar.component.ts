import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { NavigationEnd, Router, RouterLink, RouterLinkActive } from '@angular/router';
import { FormsModule } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';

import { NavbarService } from '../services/navbar.service';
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
  private navbarService = inject(NavbarService);
  private authService = inject(AuthService);

  pendingCount = 0;

  q = '';

  isDarkMode = false;

  /** Menu a tendina su mobile (sotto i 768px). */
  menuOpen = false;

  constructor() {
    // Chiude il menu mobile a ogni cambio pagina (link, ricerca, logout).
    this.router.events
      .pipe(
        filter((e) => e instanceof NavigationEnd),
        takeUntilDestroyed()
      )
      .subscribe(() => (this.menuOpen = false));
  }

  ngOnInit() {
    const savedTheme = localStorage.getItem('devnotes-theme');
    this.isDarkMode = savedTheme === 'dark';
    document.body.classList.toggle('dark-theme', this.isDarkMode);

    this.navbarService.pendingCount$
      .subscribe(c => this.pendingCount = c);

    this.loadCounter();
  }

  loadCounter() {
    if (!this.auth.hasRole('ADMIN')) {
      this.pendingCount = 0;
      return;
    }

    this.messagesService.pendingCount().subscribe({
      next: (count) => {
        this.pendingCount = count;
        this.navbarService.setPendingCount(count);
      },
      error: () => (this.pendingCount = 0),
    });
  }

  goSearch() {
    const query = this.q.trim();
    if (!query) {
      this.router.navigateByUrl('/search');
      return;
    }
    this.router.navigate(['/search'], { queryParams: { q: query } });
  }

  logout() {
    this.authService.logout();
    this.router.navigate(['/login']);
  }

  isWriterOrAdmin(): boolean {
    return this.auth.hasAnyRole('WRITER', 'ADMIN');
  }

  isRevisorOrAdmin(): boolean {
    return this.auth.hasAnyRole('REVISOR', 'ADMIN');
  }

  toggleTheme(): void {
    this.isDarkMode = !this.isDarkMode;
    document.body.classList.toggle('dark-theme', this.isDarkMode);
    localStorage.setItem('devnotes-theme', this.isDarkMode ? 'dark' : 'light');
  }
}
