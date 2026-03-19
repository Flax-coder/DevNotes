import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { ArticlesService, CreateArticlePayload } from '../../services/articles.service';
import { CategoryDto } from '../../models/category.dto';

@Component({
  selector: 'app-article-create',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './article-create.html',
  styleUrl: './article-create.css',
})
export class ArticleCreateComponent implements OnInit {
  private fb = inject(FormBuilder);
  private articlesService = inject(ArticlesService);
  private router = inject(Router);

  loading = false;
  serverError = '';
  submitted = false;

  selectedFiles: File[] = [];
  selectedFilesLabel = 'Nessun file selezionato';

  categories: CategoryDto[] = [];
  categoriesLoading = false;

  form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.minLength(3)]],
    subtitle: ['', [Validators.required, Validators.minLength(3)]],
    categoryId: [null as number | null, Validators.required],
    body: ['', [Validators.required]],
    publishDate: ['', [Validators.required]],
  });

  ngOnInit(): void {
    this.categoriesLoading = true;
    this.articlesService.getCategories().subscribe({
      next: (cats) => (this.categories = cats ?? []),
      error: () => (this.serverError = 'Errore nel caricamento categorie'),
      complete: () => (this.categoriesLoading = false),
    });
  }

  onFilesSelected(event: Event): void {
    const input = event.target as HTMLInputElement;

    if (!input.files || input.files.length === 0) {
      this.selectedFiles = [];
      this.selectedFilesLabel = 'Nessun file selezionato';
      return;
    }

    const files = Array.from(input.files);

    const MAX_MB = 5;
    const MAX_BYTES = MAX_MB * 1024 * 1024;

    const ok = files.filter(f => f.size <= MAX_BYTES);
    const discarded = files.length - ok.length;

    this.selectedFiles = ok;

    if (ok.length === 0) {
      this.selectedFilesLabel = 'Nessun file selezionato';
    } else if (ok.length === 1) {
      this.selectedFilesLabel = ok[0].name;
    } else {
      this.selectedFilesLabel = `${ok.length} file selezionati`;
    }

    if (discarded > 0) {
      this.serverError = `${discarded} file superano ${MAX_MB}MB e sono stati scartati.`;
    } else {
      this.serverError = '';
    }
  }

  onSubmit(): void {
    this.submitted = true;
    this.serverError = '';
    if (this.form.invalid || this.loading) return;

    this.loading = true;

    const payload: CreateArticlePayload = {
      title: this.form.controls.title.value.trim(),
      subtitle: this.form.controls.subtitle.value.trim(),
      body: this.form.controls.body.value.trim(),
      publishDate: this.toIsoDate(this.form.controls.publishDate.value),
      categoryId: Number(this.form.controls.categoryId.value),
    };

    this.articlesService.createWithImages(payload, this.selectedFiles).subscribe({
      next: () => {
        this.loading = false;
        this.router.navigateByUrl('/articles');
      },
      error: (err) => {
        this.loading = false;
        this.serverError = 'Errore durante la creazione';
        console.error(err);
      },
    });
  }

  cancel(): void {
    this.router.navigateByUrl('/articles');
  }

  isInvalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted);
  }

  showError(name: keyof typeof this.form.controls, errorKey: string): boolean {
    const c = this.form.controls[name];
    return c.hasError(errorKey) && (c.touched || this.submitted);
  }

  private toIsoDate(v: string): string {
    if (/^\d{4}-\d{2}-\d{2}$/.test(v)) return v;
    const m = v.match(/^(\d{2})\/(\d{2})\/(\d{4})$/);
    if (!m) return v;
    const [, dd, mm, yyyy] = m;
    return `${yyyy}-${mm}-${dd}`;
  }
}
