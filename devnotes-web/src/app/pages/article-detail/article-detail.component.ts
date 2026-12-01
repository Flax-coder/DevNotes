import { CommonModule } from '@angular/common';
import { Component, ChangeDetectorRef } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { EMPTY, switchMap, finalize } from 'rxjs';

import { ArticlesService } from '../../services/articles.service';
import { CommentsService } from '../../services/comments.service';
import { PostLikesService } from '../../services/post-likes.service';

import { ArticleApiDto } from '../../models/article-api';
import { ImageApiDto } from '../../models/image-api';
import { CommentApiDto } from '../../models/comment-api';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../auth/auth.service';
import { MarkdownComponent } from '../../shared/markdown/markdown.component';

@Component({
  selector: 'app-article-detail',
  standalone: true,
  imports: [CommonModule, RouterLink, FormsModule, MarkdownComponent],
  templateUrl: './article-detail.component.html',
  styleUrls: ['./article-detail.component.css'],
})
export class ArticleDetailComponent {
  article?: ArticleApiDto;

  comments: CommentApiDto[] = [];
  commentBody = '';

  likesCount = 0;
  liked = false;

  loading = true;
  commentsLoading = false;
  liking = false;
  submittingComment = false;

  error = '';
  commentsError = '';

  constructor(
    private route: ActivatedRoute,
    private articlesService: ArticlesService,
    private commentsService: CommentsService,
    private postLikesService: PostLikesService,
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
          this.comments = [];
          this.likesCount = 0;
          this.liked = false;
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
          this.loadLikes(data.id);
          this.loadComments(data.id);
        },
        error: (err) => {
          console.error('DETAIL ERROR:', err);
          this.error = 'Errore nel caricare l’articolo';
          this.loading = false;
        },
      });
  }

  loadLikes(articleId: number) {
    this.postLikesService.getState(articleId).subscribe({
      next: (state) => {
        this.likesCount = state.likesCount;
        this.liked = state.liked;
      },
      error: (err) => {
        console.error('LIKES ERROR:', err);
      },
    });
  }

  toggleLike() {
    if (!this.article || this.liking || !this.auth.isLoggedIn()) return;

    this.liking = true;

    this.postLikesService.toggle(this.article.id).subscribe({
      next: (res) => {
        this.liked = res.liked;
        this.likesCount = res.likesCount;
        this.liking = false;
      },
      error: (err) => {
        console.error('LIKE ERROR:', err);
        this.liking = false;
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
      },
      error: (err) => {
        console.error('COMMENTS ERROR:', err);
        this.commentsError = 'Errore nel caricare i commenti';
        this.commentsLoading = false;
      },
    });
  }

  submitComment() {
    if (!this.article || this.submittingComment) return;

    const body = this.commentBody.trim();

    if (!body) return;

    this.submittingComment = true;

    this.commentsService.create(this.article.id, body).subscribe({
      next: (createdComment) => {
        this.comments = [createdComment, ...this.comments];
        this.commentBody = '';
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

  validImages(a: ArticleApiDto | undefined): ImageApiDto[] {
    const imgs = a?.images ?? [];
    return imgs.filter((i) => (i?.path ?? '').trim().length > 0);
  }

  trackImageById(_: number, img: ImageApiDto) {
    return img.id;
  }

  trackCommentById(_: number, comment: CommentApiDto) {
    return comment.id;
  }

  onImgError(ev: Event) {
    const el = ev.target as HTMLImageElement;
    el.style.display = 'none';
  }
}