import { Component, OnInit, inject } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { NavigationEnd, Router, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { filter } from 'rxjs';

import { AuthService } from '../auth/auth.service';
import { AvatarComponent } from '../shared/avatar/avatar.component';
import { LogoComponent } from '../shared/logo/logo.component';
import { IconComponent } from '../shared/icon/icon.component';
import { LayoutService } from './layout.service';

const THEME_KEY = 'devnotes-theme';

/** Barra in alto: logo, ricerca, tema, "Scrivi" e menu utente (o Accedi / Registrati). */
@Component({
  selector: 'app-navbar',
  standalone: true,
  imports: [FormsModule, RouterLink, AvatarComponent, IconComponent, LogoComponent],
  templateUrl: './navbar.component.html',
  styleUrl: './navbar.component.css',
})
export class NavbarComponent implements OnInit {
  readonly auth = inject(AuthService);
  readonly layout = inject(LayoutService);
  private router = inject(Router);

  q = '';
  isDarkMode = false;

  constructor() {
    // Su mobile il pannello di navigazione si chiude a ogni cambio pagina.
    this.router.events
      .pipe(filter((e) => e instanceof NavigationEnd), takeUntilDestroyed())
      .subscribe(() => this.layout.closeNav());
  }

  ngOnInit(): void {
    // Tema salvato; alla prima visita segue quello del sistema operativo.
    let saved: string | null = null;
    try { saved = localStorage.getItem(THEME_KEY); } catch { /* storage non disponibile */ }
    this.isDarkMode = saved
      ? saved === 'dark'
      : window.matchMedia?.('(prefers-color-scheme: dark)').matches ?? false;
    document.body.classList.toggle('dark-theme', this.isDarkMode);
  }

  goSearch(): void {
    const query = this.q.trim();
    this.router.navigate(['/search'], query ? { queryParams: { q: query } } : {});
  }

  logout(): void {
    this.auth.signOut();
    this.router.navigate(['/login']);
  }

  canModerate(): boolean {
    return this.auth.hasAnyRole('MODERATOR', 'ADMIN');
  }

  toggleTheme(): void {
    this.isDarkMode = !this.isDarkMode;
    document.body.classList.toggle('dark-theme', this.isDarkMode);
    try { localStorage.setItem(THEME_KEY, this.isDarkMode ? 'dark' : 'light'); } catch { /* ignorato */ }
  }
}
