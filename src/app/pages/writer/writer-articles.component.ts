import { Component, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { Router, RouterModule } from '@angular/router';
import { ArticlesService } from '../../services/articles.service';
import { ArticleApiDto } from '../../models/article-api';

@Component({
  selector: 'app-writer-articles',
  standalone: true,
  imports: [CommonModule, RouterModule],
  templateUrl: './writer-articles.component.html',
  styleUrl: './writer-articles.component.css',
})
export class WriterArticlesComponent implements OnInit {
  private articlesService = inject(ArticlesService);
  private router = inject(Router);

  loading = false;
  error = '';
  items: ArticleApiDto[] = [];

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = '';

    this.articlesService.getMine().subscribe({
      next: (res) => (this.items = res ?? []),
      error: (err) => {
        console.error(err);
        this.error = 'Errore nel caricamento dei tuoi articoli';
        this.loading = false;
      },
      complete: () => (this.loading = false),
    });
  }

  goCreate(): void {
    this.router.navigateByUrl('/articles/create');
  }

  edit(id: number): void {
    this.router.navigateByUrl(`/articles/${id}`);
  }

  remove(id: number): void {
    const ok = confirm('Vuoi davvero cancellare questo articolo?');
    if (!ok) return;

    this.articlesService.delete(id).subscribe({
      next: () => this.load(),
      error: (err: any) => {
        console.error(err);
        this.error = 'Errore durante la cancellazione';
      },
    });
  }

  trackById(_: number, a: ArticleApiDto) {
    return (a as any).id;
  }

  getCoverUrl(a: any): string | null {
    const images = a?.images ?? [];
    const path = images.find((img: any) => (img?.path ?? '').trim().length > 0)?.path?.trim();
    return path && path.length ? path : null;
  }

  onCoverError(ev: Event) {
    const img = ev.target as HTMLImageElement;
    img.style.display = 'none';
  }
}