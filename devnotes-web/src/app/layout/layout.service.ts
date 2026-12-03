import { Injectable, signal } from '@angular/core';

/** Stato condiviso tra header e barra laterale: su mobile la barra è un pannello che si apre dal ☰. */
@Injectable({ providedIn: 'root' })
export class LayoutService {
  readonly navOpen = signal(false);

  toggleNav(): void {
    this.navOpen.update((open) => !open);
  }

  closeNav(): void {
    this.navOpen.set(false);
  }
}
