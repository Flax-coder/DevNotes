import { Component, OnDestroy, OnInit, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';

import { TagInputComponent } from '../../shared/tag-input/tag-input.component';
import { MarkdownEditorComponent } from '../../shared/markdown-editor/markdown-editor.component';
import { IconComponent } from '../../shared/icon/icon.component';
import { ArticlesService, CreateArticlePayload } from '../../services/articles.service';
import { CategoryDto } from '../../models/category.dto';

const MAX_IMAGE_MB = 5;
const IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp'];

@Component({
  selector: 'app-article-create',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterLink, TagInputComponent, MarkdownEditorComponent, IconComponent],
  templateUrl: './article-create.html',
  styleUrl: '../../shared/editor-form.css',
})
export class ArticleCreateComponent implements OnInit, OnDestroy {
  private fb = inject(FormBuilder);
  private articlesService = inject(ArticlesService);
  private router = inject(Router);

  loading = false;
  serverError = '';
  submitted = false;

  /** Immagini scelte, con l'URL locale per l'anteprima (liberato quando non serve più). */
  selected: { file: File; url: string }[] = [];

  categories: CategoryDto[] = [];
  categoriesLoading = false;

  form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
    subtitle: ['', [Validators.required, Validators.minLength(3), Validators.maxLength(100)]],
    categoryId: [null as number | null, Validators.required],
    body: ['', [Validators.required, Validators.maxLength(50000)]],
    tags: [[] as string[]],
  });

  ngOnInit(): void {
    this.categoriesLoading = true;
    this.articlesService.getCategories().subscribe({
      next: (cats) => (this.categories = cats ?? []),
      error: () => (this.serverError = 'Errore nel caricamento delle categorie'),
      complete: () => (this.categoriesLoading = false),
    });
  }

  ngOnDestroy(): void {
    this.selected.forEach((f) => URL.revokeObjectURL(f.url));
  }

  onFilesSelected(event: Event): void {
    const input = event.target as HTMLInputElement;
    const files = Array.from(input.files ?? []);
    input.value = ''; // così si può riscegliere lo stesso file

    const ok = files.filter((f) => IMAGE_TYPES.includes(f.type) && f.size <= MAX_IMAGE_MB * 1024 * 1024);
    this.selected = [...this.selected, ...ok.map((file) => ({ file, url: URL.createObjectURL(file) }))];

    const discarded = files.length - ok.length;
    this.serverError = discarded > 0
      ? `${discarded} file scartat${discarded === 1 ? 'o' : 'i'}: servono JPEG, PNG o WebP fino a ${MAX_IMAGE_MB} MB.`
      : '';
  }

  removeFile(index: number): void {
    URL.revokeObjectURL(this.selected[index].url);
    this.selected = this.selected.filter((_, i) => i !== index);
  }

  onSubmit(): void {
    this.submitted = true;
    this.serverError = '';
    if (this.form.invalid) {
      this.form.markAllAsTouched();
      this.serverError = 'Controlla i campi evidenziati.';
      return;
    }
    if (this.loading) return;

    this.loading = true;

    const payload: CreateArticlePayload = {
      title: this.form.controls.title.value.trim(),
      subtitle: this.form.controls.subtitle.value.trim(),
      body: this.form.controls.body.value.trim(),
      categoryId: Number(this.form.controls.categoryId.value),
      tags: this.form.controls.tags.value,
    };

    this.articlesService.createWithImages(payload, this.selected.map((f) => f.file)).subscribe({
      next: (created) => {
        this.loading = false;
        // Si apre l'articolo appena pubblicato
        this.router.navigate(created?.id ? ['/articles', created.id] : ['/']);
      },
      error: (err) => {
        this.loading = false;
        this.serverError = err?.error?.message || 'Errore durante la pubblicazione';
      },
    });
  }

  cancel(): void {
    this.router.navigateByUrl('/writer/articles');
  }

  isInvalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted);
  }
}
