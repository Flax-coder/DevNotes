import { Component, EventEmitter, Input, Output, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router } from '@angular/router';

import { AuthService } from '../../auth/auth.service';
import { UsersService } from '../../services/users.service';
import { FollowState } from '../../models/user-summary';

/**
 * Pulsante Segui / Segui già, riutilizzato nel profilo, nei suggerimenti e nelle liste.
 * Se non sei loggato porta al login. Non compare sul tuo stesso handle.
 */
@Component({
  selector: 'app-follow-button',
  standalone: true,
  imports: [CommonModule],
  template: `
    <button
      *ngIf="!isMe()"
      type="button"
      class="follow-btn"
      [class.following]="following"
      [attr.aria-pressed]="following"
      [disabled]="busy"
      (click)="toggle()"
    >
      {{ following ? 'Segui già' : 'Segui' }}
    </button>
  `,
  styles: [`
    .follow-btn {
      height: 30px;
      border: 1px solid var(--primary);
      background: var(--primary);
      color: var(--on-primary);
      border-radius: var(--radius-sm);
      padding: 0 12px;
      font-weight: 600;
      font-size: 0.82rem;
      cursor: pointer;
      white-space: nowrap;
    }
    .follow-btn:hover:not(:disabled) {
      background: var(--primary-hover);
      border-color: var(--primary-hover);
    }
    .follow-btn.following {
      background: transparent;
      border-color: var(--border);
      color: var(--muted);
    }
    .follow-btn.following:hover:not(:disabled) {
      background: var(--card-2);
      color: var(--text);
    }
    .follow-btn:disabled {
      opacity: 0.6;
      cursor: not-allowed;
    }
  `],
})
export class FollowButtonComponent {
  private users = inject(UsersService);
  private auth = inject(AuthService);
  private router = inject(Router);

  @Input({ required: true }) handle!: string;
  @Input() following = false;
  /** Emesso dopo ogni segui / smetti di seguire riuscito (con il nuovo numero di follower). */
  @Output() changed = new EventEmitter<FollowState>();

  busy = false;

  isMe(): boolean {
    return this.auth.isLoggedIn() && this.auth.getHandle() === this.handle;
  }

  toggle(): void {
    if (!this.auth.isLoggedIn()) {
      this.router.navigate(['/login']);
      return;
    }

    this.busy = true;
    const request = this.following ? this.users.unfollow(this.handle) : this.users.follow(this.handle);

    request.subscribe({
      next: (state) => {
        this.following = state.following;
        this.busy = false;
        this.changed.emit(state);
      },
      error: () => {
        this.busy = false;
      },
    });
  }
}
