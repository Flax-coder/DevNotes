import { Component, DestroyRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { switchMap } from 'rxjs';

import { UsersService } from '../../services/users.service';
import { AuthService } from '../../auth/auth.service';
import { PublicProfileDto } from '../../models/public-profile';
import { FollowState } from '../../models/user-summary';
import { FollowButtonComponent } from '../../shared/follow-button/follow-button.component';

/** Profilo pubblico di un utente: /u/:handle */
@Component({
  selector: 'app-public-profile',
  standalone: true,
  imports: [CommonModule, RouterLink, FollowButtonComponent],
  templateUrl: './public-profile.component.html',
  styleUrl: './public-profile.component.css',
})
export class PublicProfileComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private users = inject(UsersService);
  private destroyRef = inject(DestroyRef);
  auth = inject(AuthService);

  profile: PublicProfileDto | null = null;
  loading = true;
  notFound = false;
  error = '';

  ngOnInit(): void {
    // switchMap: passando da un profilo all'altro (stessa pagina) si annulla la richiesta precedente.
    this.route.paramMap
      .pipe(
        switchMap((params) => {
          this.loading = true;
          this.notFound = false;
          this.error = '';
          this.profile = null;
          return this.users.getPublicProfile(params.get('handle') ?? '');
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: (p) => {
          this.profile = p;
          this.loading = false;
        },
        error: (err) => {
          this.loading = false;
          if (err?.status === 404) this.notFound = true;
          else this.error = 'Errore nel caricamento del profilo';
        },
      });
  }

  /** true se è il profilo dell'utente loggato (mostra "Modifica profilo"). */
  isMe(): boolean {
    return !!this.profile && this.auth.isLoggedIn() && this.auth.getHandle() === this.profile.handle;
  }

  /** Dopo segui / smetti di seguire: aggiorna stato e contatore senza ricaricare la pagina. */
  onFollowChanged(state: FollowState): void {
    if (!this.profile) return;
    this.profile = { ...this.profile, followedByMe: state.following, followersCount: state.followersCount };
  }

  initial(): string {
    return (this.profile?.displayName || this.profile?.handle || '?').charAt(0).toUpperCase();
  }
}
