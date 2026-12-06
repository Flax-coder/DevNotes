import { Component, DestroyRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { Subscription, switchMap } from 'rxjs';

import { UsersService } from '../../services/users.service';
import { AuthService } from '../../auth/auth.service';
import { PublicProfileDto } from '../../models/public-profile';
import { NoteType, noteTypeSummary } from '../../models/note-type';
import { ArticleApiDto } from '../../models/article-api';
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
  static readonly PAGE_SIZE = 10;

  private route = inject(ActivatedRoute);
  private users = inject(UsersService);
  private destroyRef = inject(DestroyRef);
  auth = inject(AuthService);

  profile: PublicProfileDto | null = null;
  /** Tipo di nota scelto nelle schede; null = tutte. */
  typeFilter: NoteType | null = null;
  /** Note caricate finora (a pagine, con «Carica altri»). */
  articles: ArticleApiDto[] = [];
  hasNext = false;
  loadingArticles = false;
  loadingMore = false;
  articlesError = '';
  private nextPage = 0;
  private articlesSub?: Subscription;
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
          this.articlesSub?.unsubscribe();
          this.articles = [];
          return this.users.getPublicProfile(params.get('handle') ?? '');
        }),
        takeUntilDestroyed(this.destroyRef)
      )
      .subscribe({
        next: (p) => {
          this.profile = p;
          this.loading = false;
          this.resetArticles();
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

  /** Scheda di un tipo di nota (null = tutte): si ricomincia dalla prima pagina di quel tipo. */
  selectType(type: NoteType | null): void {
    if (this.typeFilter === type) return;
    this.typeFilter = type;
    this.resetArticles();
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadingMore = true;
    this.loadArticles();
  }

  private resetArticles(): void {
    this.articles = [];
    this.nextPage = 0;
    this.hasNext = false;
    this.articlesError = '';
    this.loadingArticles = true;
    this.loadArticles();
  }

  /**
   * Carica la pagina successiva. Cambiando scheda (o profilo) mentre una pagina sta arrivando,
   * la richiesta vecchia si annulla: non mescola note di un altro tipo.
   */
  private loadArticles(): void {
    if (!this.profile) return;
    this.articlesSub?.unsubscribe();
    this.articlesSub = this.users
      .getArticles(this.profile.handle, this.typeFilter, this.nextPage, PublicProfileComponent.PAGE_SIZE)
      .pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe({
        next: (page) => {
          this.articles = [...this.articles, ...page.items];
          this.hasNext = page.hasNext;
          this.nextPage = page.page + 1;
          this.loadingArticles = false;
          this.loadingMore = false;
        },
        error: () => {
          this.articlesError = 'Errore nel caricamento delle note';
          this.loadingArticles = false;
          this.loadingMore = false;
        },
      });
  }
}
