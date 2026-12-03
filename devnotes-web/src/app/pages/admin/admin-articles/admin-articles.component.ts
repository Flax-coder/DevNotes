import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AdminArticleDto } from '../../../models/admin-article-api';
import { AdminArticlesService } from '../../../services/admin-articles.service';
import { Router } from '@angular/router';
import { ImageApiDto } from '../../../models/image-api';
import { AdminImagesService } from '../../../services/admin-images.service';

import { RouterLink } from '@angular/router';
import { IconComponent } from '../../../shared/icon/icon.component';
import { NoteTypeBadgeComponent } from '../../../shared/note-type-badge/note-type-badge.component';

@Component({
  selector: 'app-admin-articles',
  standalone: true,
  imports: [CommonModule, RouterLink, IconComponent, NoteTypeBadgeComponent],
  templateUrl: './admin-articles.component.html',
  styleUrl: './admin-articles.component.css',
})
export class AdminArticlesComponent implements OnInit {
  articles: AdminArticleDto[] = [];
  loading = false;
  error: string | null = null;
  selectedArticle: { id: number; title: string } | null = null;
  images: ImageApiDto[] = [];
  imagesLoading = false;
  imagesError: string | null = null;

  constructor(private router: Router, private adminArticles: AdminArticlesService, private adminImages: AdminImagesService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = null;

    this.adminArticles.getArticles().subscribe({
      next: (data) => { this.articles = data; this.loading = false; },
      error: () => { this.error = 'Errore nel caricamento articoli.'; this.loading = false; }
    });
  }

  editArticle(id: number) {
    this.router.navigate(['/admin', 'articles', id, 'edit']);
  }

  deleteArticle(id: number, title: string): void {
    const sure = confirm(`Eliminare l'articolo "${title}"?`);
    if (!sure) return;

    this.adminArticles.deleteArticle(id).subscribe({
      next: () => this.articles = this.articles.filter(a => a.id !== id),
      error: (err) => (this.error = err?.error?.message || 'Errore nell’eliminazione dell’articolo.'),
    });
  }

  imageSrc(img: ImageApiDto): string {
    return img.path;
  }

  openImagesModal(articleId: number, title: string) {
    this.selectedArticle = { id: articleId, title };
    this.images = [];
    this.imagesError = null;
    this.imagesLoading = true;

    this.adminImages.getByArticle(articleId).subscribe({
      next: (data) => {
        this.images = data ?? [];
        this.imagesLoading = false;
      },
      error: () => {
        this.imagesError = 'Errore nel caricamento immagini.';
        this.imagesLoading = false;
      },
    });
  }

  closeImagesModal() {
    this.selectedArticle = null;
    this.images = [];
    this.imagesError = null;
    this.imagesLoading = false;
  }

  deleteImage(img: ImageApiDto) {
    const sure = confirm('Eliminare questa immagine?');
    if (!sure) return;

    this.adminImages.deleteImage(img.id).subscribe({
      next: () => {
        this.images = this.images.filter((x) => x.id !== img.id);
      },
      error: () => {
        this.imagesError = "Errore durante l'eliminazione dell'immagine.";
      },
    });
  }
}