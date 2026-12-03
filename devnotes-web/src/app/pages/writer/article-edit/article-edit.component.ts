import { CommonModule } from '@angular/common';
import { Component } from '@angular/core';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';
import { IconComponent } from '../../../shared/icon/icon.component';
import { ArticleApiDto } from '../../../models/article-api';

import { TagInputComponent } from '../../../shared/tag-input/tag-input.component';
import { MarkdownEditorComponent } from '../../../shared/markdown-editor/markdown-editor.component';
import { ArticlesService } from '../../../services/articles.service';
import { CategoryDto } from '../../../models/category.dto';
import { ImageApiDto } from '../../../models/image-api';
import { forkJoin } from 'rxjs';

@Component({
  selector: 'app-article-edit',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule, TagInputComponent, MarkdownEditorComponent, IconComponent],
  templateUrl: './article-edit.component.html',
  styleUrl: '../../../shared/editor-form.css',
})
export class ArticleEditComponent {
  id!: number;

  loading = true;
  saving = false;
  uploading = false;
  deleting = new Set<number>();

  error: string | null = null;

  categories: CategoryDto[] = [];

  images: ImageApiDto[] = [];

  form: FormGroup;

  /** Articolo caricato (per il link "Vedi articolo"). */
  article: ArticleApiDto | null = null;

  private initialValueJson = '';

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private router: Router,
    private articles: ArticlesService
  ) {
    this.form = this.fb.group({
      title: ['', [Validators.required, Validators.maxLength(100)]],
      subtitle: ['', [Validators.required, Validators.maxLength(100)]],
      content: ['', [Validators.required]],
      categoryId: [null as number | null, [Validators.required]],
      tags: [[] as string[]],
    });
  }

  ngOnInit(): void {
    this.id = Number(this.route.snapshot.paramMap.get('id'));
    this.loading = true;
    this.error = null;

    forkJoin({
      cats: this.articles.getCategories(),
      art: this.articles.getWriterArticleById(this.id),
    }).subscribe({
      next: ({ cats, art }) => {
        this.article = art;
        const categories = cats ?? [];
        this.categories = categories;

        const catId =
          art?.categoryName
            ? (categories.find(c => c.name === art.categoryName)?.id ?? null)
            : null;

        this.form.patchValue({
          title: art?.title ?? '',
          subtitle: art?.subtitle ?? '',
          content: art?.body ?? '',
          categoryId: catId,
          tags: art?.tags ?? [],
        });

        this.form.markAsPristine();
        this.initialValueJson = JSON.stringify(this.form.getRawValue());
        this.refreshImages();
        this.loading = false;
      },
      error: () => {
        this.error = 'Articolo non trovato, oppure non puoi modificarlo.';
        this.loading = false;
      },
    });
  }

  refreshImages(): void {
    this.articles.getImages(this.id).subscribe({
      next: (imgs) => (this.images = (imgs ?? []).filter(Boolean)),
      error: (err) => {
        if (err?.status === 401 || err?.status === 403) {
          this.images = [];
          return;
        }
        this.images = [];
        this.error = 'Errore nel caricamento immagini.';
      },
    });
  }

  /** Le immagini scelte si caricano subito: non serve "Salva modifiche". */
  onNewFilesChange(ev: Event): void {
    const input = ev.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    input.value = '';

    const MAX_BYTES = 5 * 1024 * 1024;
    const ok = files.filter((f) => ['image/jpeg', 'image/png', 'image/webp'].includes(f.type) && f.size <= MAX_BYTES);
    this.error = ok.length !== files.length ? 'Alcuni file sono stati scartati: servono JPEG, PNG o WebP fino a 5 MB.' : null;
    if (!ok.length) return;

    this.uploading = true;
    this.articles.uploadImages(this.id, ok).subscribe({
      next: () => {
        this.uploading = false;
        this.refreshImages();
      },
      error: () => {
        this.error = 'Errore durante il caricamento delle immagini.';
        this.uploading = false;
      },
    });
  }

  deleteOneImage(img: ImageApiDto): void {
    if (!img?.id) return;

    this.deleting.add(img.id);
    this.error = null;

    this.articles.deleteImage(img.id).subscribe({
      next: () => {
        this.images = this.images.filter(x => x.id !== img.id);
        this.deleting.delete(img.id);
      },

      error: () => {
        this.error = 'Errore durante la rimozione immagine.';
        this.deleting.delete(img.id);
      }
    });
  }

  save(): void {
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.error = 'Controlla i campi evidenziati.';
      return;
    }

    this.saving = true;
    this.error = null;

    const raw = this.form.getRawValue();
    const categoryId =
      raw.categoryId === '' || raw.categoryId == null ? null : Number(raw.categoryId);

    const payload = {
      title: raw.title,
      subtitle: raw.subtitle,
      body: raw.content ?? '',
      categoryId,
      tags: (raw.tags ?? []) as string[],
    };

    this.articles.updateWriter(this.id, payload).subscribe({
      next: () => {
        this.saving = false;
        this.router.navigateByUrl('/writer/articles')
      },
      error: (err) => {
        // Es. "Puoi usare al massimo 5 tag"
        this.error = err?.error?.message || 'Errore durante il salvataggio.';
        this.saving = false;
      },
    });
  }

  cancel(): void {
    this.router.navigateByUrl('/writer/articles');
  }

  /** Attivo solo se qualcosa è cambiato (le immagini si salvano già da sole). */
  canSave(): boolean {
    if (this.saving) return false;
    return JSON.stringify(this.form.getRawValue()) !== this.initialValueJson;
  }

  isInvalid(name: string): boolean {
    const c = this.form.get(name);
    return !!c && c.invalid && c.touched;
  }
}
