import { Component, DestroyRef, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';

import { UsersService } from '../../services/users.service';
import { UserSummary } from '../../models/user-summary';

type FollowListKind = 'followers' | 'following';

/**
 * /u/:handle/followers e /u/:handle/following: lo stesso componente,
 * la rotta dice quale lista mostrare (data.kind).
 */
import { AvatarComponent } from '../../shared/avatar/avatar.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { SidePanelComponent } from '../../shared/side-panel/side-panel.component';

@Component({
  selector: 'app-follow-list',
  standalone: true,
  imports: [CommonModule, RouterLink, AvatarComponent, IconComponent, SidePanelComponent],
  templateUrl: './follow-list.component.html',
  styleUrl: './follow-list.component.css',
})
export class FollowListComponent implements OnInit {
  static readonly PAGE_SIZE = 20;

  private route = inject(ActivatedRoute);
  private users = inject(UsersService);
  private destroyRef = inject(DestroyRef);

  handle = '';
  kind: FollowListKind = 'followers';

  people: UserSummary[] = [];
  total = 0;
  hasNext = false;
  loading = true;
  loadingMore = false;
  notFound = false;
  error = '';
  private nextPage = 0;

  ngOnInit(): void {
    this.kind = this.route.snapshot.data['kind'] as FollowListKind;

    // Stesso componente per handle diversi: si ricarica quando cambia il parametro.
    this.route.paramMap.pipe(takeUntilDestroyed(this.destroyRef)).subscribe((params) => {
      this.handle = params.get('handle') ?? '';
      this.people = [];
      this.nextPage = 0;
      this.notFound = false;
      this.error = '';
      this.loading = true;
      this.loadPage();
    });
  }

  title(): string {
    return this.kind === 'followers' ? 'Follower' : 'Seguiti';
  }

  emptyMessage(): string {
    return this.kind === 'followers'
      ? 'Ancora nessun follower.'
      : 'Non segue ancora nessuno.';
  }

  loadMore(): void {
    if (this.loadingMore || !this.hasNext) return;
    this.loadingMore = true;
    this.loadPage();
  }

  private loadPage(): void {
    this.users.getFollowList(this.handle, this.kind, this.nextPage, FollowListComponent.PAGE_SIZE).subscribe({
      next: (page) => {
        this.people = [...this.people, ...page.items];
        this.total = page.totalElements;
        this.hasNext = page.hasNext;
        this.nextPage = page.page + 1;
        this.loading = false;
        this.loadingMore = false;
      },
      error: (err) => {
        this.loading = false;
        this.loadingMore = false;
        if (err?.status === 404) this.notFound = true;
        else this.error = 'Errore nel caricamento della lista';
      },
    });
  }

}
