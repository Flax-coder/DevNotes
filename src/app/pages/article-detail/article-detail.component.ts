import { Component, ChangeDetectorRef } from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { CommonModule } from '@angular/common';
import { ArticlesService } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';
import { switchMap, finalize } from 'rxjs/operators';
import { EMPTY } from 'rxjs';
import { ImageApiDto } from '../../models/image-api';

@Component({
  selector: 'app-article-detail',
  standalone: true,
  imports: [CommonModule, RouterLink],
  templateUrl: './article-detail.component.html',
  styleUrls: ['./article-detail.component.css']
})
export class ArticleDetailComponent {
  article?: ArticleApiDto;
  loading = true;
  error = '';

  constructor(
    private route: ActivatedRoute,
    private articlesService: ArticlesService,
    private cdr: ChangeDetectorRef
  ) {}

  ngOnInit() {
    this.route.paramMap
      .pipe(
        switchMap(params => {
          this.loading = true;
          this.error = '';
          this.article = undefined;
          this.cdr.detectChanges();

          const idParam = params.get('id');
          const id = Number(idParam);

          console.log('DETAIL ID:', idParam, '=>', id);

          if (!idParam || Number.isNaN(id)) {
            this.error = 'ID articolo non valido';
            this.loading = false;
            return EMPTY;
          }

          return this.articlesService.getById(id).pipe(
            finalize(() => {
              this.loading = false;
              console.log('DETAIL loading=false');
            })
          );
        })
      )
      .subscribe({
        next: (data) => {
          console.log('DETAIL DATA:', data);
          this.article = data;
        },
        error: (err) => {
          console.error('DETAIL ERROR:', err);
          this.error = 'Errore nel caricare l’articolo';
          this.loading = false;
        }
      });
  }

  validImages(a: ArticleApiDto | undefined): ImageApiDto[] {
    const imgs = a?.images ?? [];
    return imgs.filter(i => (i?.path ?? '').trim().length > 0);
  }

  trackImageById(_: number, img: ImageApiDto) {
    return img.id;
  }

  onImgError(ev: Event) {
    const el = ev.target as HTMLImageElement;
    el.style.display = 'none';
  }
}

