import { CommonModule } from '@angular/common';
import { Component, ChangeDetectorRef, ElementRef, inject } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { EMPTY, switchMap, finalize } from 'rxjs';

import { ArticlesService } from '../../services/articles.service';
import { CommentsService } from '../../services/comments.service';

import { ArticleApiDto } from '../../models/article-api';
import { ImageApiDto } from '../../models/image-api';
import { CommentApiDto } from '../../models/comment-api';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../auth/auth.service';
import { MarkdownComponent } from '../../shared/markdown/markdown.component';
import { AvatarComponent } from '../../shared/avatar/avatar.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { FollowButtonComponent } from '../../shared/follow-button/follow-button.component';
import { EmojiPickerComponent } from '../../shared/emoji-picker/emoji-picker.component';
import { ReactionBarComponent } from '../../shared/reaction-bar/reaction-bar.component';
import { UsersService } from '../../services/users.service';
import { PublicProfileDto } from '../../models/public-profile';
import { FollowState } from '../../models/user-summary';
import { readingMinutes, timeAgo } from '../../utils/time';
import { NoteTypeBadgeComponent } from '../../shared/note-type-badge/note-type-badge.component';
import { ReportButtonComponent } from '../../shared/report-button/report-button.component';

import { SecretWarningComponent } from '../../shared/secret-warning/secret-warning.component';
import { findSecrets, SecretFinding } from '../../utils/secret-scan';

@Component({
  selector: 'app-article-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule, MarkdownComponent, AvatarComponent, IconComponent, FollowButtonComponent, EmojiPickerComponent, ReactionBarComponent, NoteTypeBadgeComponent, ReportButtonComponent, SecretWarningComponent],
  templateUrl: './article-detail.component.html',
  styleUrls: ['./article-detail.component.css'],
})
export class ArticleDetailComponent {
  article?: ArticleApiDto;
  /** Profilo pubblico dell'autore, per la scheda "Sull'autore" nella colonna laterale. */
  author: PublicProfileDto | null = null;

  private users = inject(UsersService);
  private host = inject(ElementRef<HTMLElement>);

  comments: CommentApiDto[] = [];
  commentBody = '';

  loading = true;
  commentsLoading = false;
  submittingComment = false;

  error = '';
  commentsError = '';

  constructor(
    private route: ActivatedRoute,
    private articlesService: ArticlesService,
    private commentsService: CommentsService,
    private cdr: ChangeDetectorRef,
    public auth: AuthService
  ) {}

  ngOnInit() {
    this.route.paramMap
      .pipe(
        switchMap((params) => {
          this.loading = true;
          this.error = '';
          this.article = undefined;
          this.author = null;
          this.comments = [];
          this.cdr.detectChanges();

          const idParam = params.get('id');
          const id = Number(idParam);

          if (!idParam || Number.isNaN(id)) {
            this.error = 'ID articolo non valido';
            this.loading = false;
            return EMPTY;
          }

          return this.articlesService.getById(id).pipe(
            finalize(() => {
              this.loading = false;
              this.cdr.detectChanges();
            })
          );
        })
      )
      .subscribe({
        next: (data) => {
          this.article = data;
          this.loadComments(data.id);
          this.loadAuthor(data.authorHandle);
        },
        error: (err) => {
          console.error('DETAIL ERROR:', err);
          this.error = 'Errore nel caricare l’articolo';
          this.loading = false;
        },
      });
  }

  loadComments(articleId: number) {
    this.commentsLoading = true;
    this.commentsError = '';

    this.commentsService.getByArticle(articleId).subscribe({
      next: (comments) => {
        this.comments = comments ?? [];
        this.commentsLoading = false;
        this.scrollToFragment();
      },
      error: (err) => {
        console.error('COMMENTS ERROR:', err);
        this.commentsError = 'Errore nel caricare i commenti';
        this.commentsLoading = false;
      },
    });
  }

  /** Segreti trovati nel testo all'ultimo tentativo di invio (vedi utils/secret-scan). */
  secretFindings: SecretFinding[] = [];
  /** Testo per cui l'avviso è già stato mostrato: un secondo clic senza modifiche invia comunque. */
  private secretsWarnedFor: string | null = null;

  /** true se bisogna fermarsi a mostrare l'avviso; false se si può inviare. */
  private warnAboutSecrets(text: string): boolean {
    const found = findSecrets(text);
    if (found.length === 0 || this.secretsWarnedFor === text) {
      this.secretFindings = found.length ? this.secretFindings : [];
      return false;
    }
    this.secretFindings = found;
    this.secretsWarnedFor = text;
    return true;
  }

  submitComment() {
    if (!this.article || this.submittingComment) return;

    const body = this.commentBody.trim();

    if (!body) return;
    if (this.warnAboutSecrets(body)) return;

    this.submittingComment = true;

    this.commentsService.create(this.article.id, body).subscribe({
      next: (createdComment) => {
        this.comments = [createdComment, ...this.comments];
        this.commentBody = '';
        this.secretFindings = [];
        this.submittingComment = false;
      },
      error: (err) => {
        console.error('CREATE COMMENT ERROR:', err);
        // Il backend spiega cosa non va (es. "Massimo 1000 caratteri").
        this.commentsError = err?.error?.message || 'Errore nel pubblicare il commento';
        this.submittingComment = false;
      },
    });
  }

  /** La scheda dell'autore è un di più: se non arriva, la pagina funziona lo stesso. */
  private loadAuthor(handle: string | null | undefined) {
    if (!handle) return;
    this.users.getPublicProfile(handle).subscribe({
      next: (p) => (this.author = p),
      error: () => (this.author = null),
    });
  }

  /**
   * Link "commenti" dalle card (/articles/1#commenti): la sezione esiste solo dopo il caricamento,
   * quindi lo scroll automatico del router arriverebbe troppo presto.
   */
  private scrollToFragment() {
    if (this.route.snapshot.fragment === 'commenti') setTimeout(() => this.scrollToComments());
  }

  scrollToComments() {
    this.host.nativeElement.querySelector('#commenti')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  }

  onFollowChanged(state: FollowState) {
    if (!this.author) return;
    this.author = { ...this.author, followedByMe: state.following, followersCount: state.followersCount };
  }

  /** "Segnala" solo per chi ha fatto il login e non sui propri commenti. */
  canReportComment(c: CommentApiDto): boolean {
    return this.auth.isLoggedIn() && !!c.authorHandle && c.authorHandle !== this.auth.getHandle();
  }

  isMine(): boolean {
    return !!this.article?.authorHandle && this.auth.isLoggedIn() && this.article.authorHandle === this.auth.getHandle();
  }

  when(date: string | null | undefined): string {
    return timeAgo(date);
  }

  minutes(): number {
    return readingMinutes(this.article?.body);
  }

  validImages(a: ArticleApiDto | undefined): ImageApiDto[] {
    const imgs = a?.images ?? [];
    return imgs.filter((i) => (i?.path ?? '').trim().length > 0);
  }

  onImgError(ev: Event) {
    const el = ev.target as HTMLImageElement;
    el.style.display = 'none';
  }
}