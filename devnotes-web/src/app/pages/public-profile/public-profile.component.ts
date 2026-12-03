import { Component, DestroyRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { switchMap } from 'rxjs';

import { UsersService } from '../../services/users.service';
import { AuthService } from '../../auth/auth.service';
import { PublicProfileDto } from '../../models/public-profile';
import { DEFAULT_NOTE_TYPE, NoteType, noteTypeSummary } from '../../models/note-type';
import { FollowState } from '../../models/user-summary';
import { FollowButtonComponent } from '../../shared/follow-button/follow-button.component';
import { AvatarComponent } from '../../shared/avatar/avatar.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { PostCardComponent } from '../../shared/post-card/post-card.component';
import { monthYear } from '../../utils/time';

/** Profilo pubblico di un utente: /u/:handle */
@Component({
  selector: 'app-public-profile',
  standalone: true,
  imports: [CommonModule, RouterLink, FollowButtonComponent, AvatarComponent, IconComponent, PostCardComponent],
  templateUrl: './public-profile.component.html',
  styleUrl: './public-profile.component.css',
})
export class PublicProfileComponent implements OnInit {
  private route = inject(ActivatedRoute);
  private users = inject(UsersService);
  private destroyRef = inject(DestroyRef);
  auth = inject(AuthService);

  profile: PublicProfileDto | null = null;
  /** Tipo di nota scelto nelle schede; null = tutte. */
  typeFilter: NoteType | null = null;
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
          this.typeFilter = null;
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

  readonly monthYear = monthYear;

  /** Schede "🐛 Bug risolto · 2": solo i tipi usati, nell'ordine standard. */
  typeSummary() {
    return noteTypeSummary(this.profile?.noteTypeCounts);
  }

  visibleArticles() {
    const all = this.profile?.articles ?? [];
    return this.typeFilter ? all.filter((a) => (a.noteType ?? DEFAULT_NOTE_TYPE) === this.typeFilter) : all;
  }

  /**
   * Argomenti di cui scrive: i tag dei suoi articoli, dal più usato.
   * Per chi visita il profilo (anche un recruiter) è un riassunto delle sue competenze.
   */
  topics(): { name: string; count: number }[] {
    const counts = new Map<string, number>();
    for (const a of this.profile?.articles ?? []) {
      for (const t of a.tags ?? []) counts.set(t, (counts.get(t) ?? 0) + 1);
    }
    return [...counts.entries()]
      .map(([name, count]) => ({ name, count }))
      .sort((x, y) => y.count - x.count || x.name.localeCompare(y.name))
      .slice(0, 12);
  }
}
