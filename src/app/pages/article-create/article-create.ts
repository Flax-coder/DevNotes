import { Component, inject, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { ArticlesService } from '../../services/articles.service';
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
  selectedFile: File | null = null;

  categories: CategoryDto[] = [];
  categoriesLoading = false;

  form = this.fb.nonNullable.group({
    title: ['', [Validators.required, Validators.minLength(3)]],
    subtitle: [''],
    categoryId: [null as number | null, Validators.required],
    body: ['', [Validators.required]], // <-- era "content" nel tuo TS
    publishDate: [''],
  });

  ngOnInit(): void {
    this.categoriesLoading = true;

    this.articlesService.getCategories().subscribe({
      next: (cats) => (this.categories = cats ?? []),
      error: () => (this.serverError = 'Errore nel caricamento categorie'),
      complete: () => (this.categoriesLoading = false),
    });
  }

  isInvalid(name: keyof typeof this.form.controls): boolean {
    const c = this.form.controls[name];
    return c.invalid && (c.touched || this.submitted);
  }

  showError(name: keyof typeof this.form.controls, errorKey: string): boolean {
    const c = this.form.controls[name];
    return c.hasError(errorKey) && (c.touched || this.submitted);
  }

  onSubmit(): void {
    this.submitted = true;
    this.serverError = '';
    if (this.form.invalid || this.loading) return;

    this.loading = true;

    const v = this.form.getRawValue();

    const fd = new FormData();
    fd.append('title', v.title);
    fd.append('subtitle', v.subtitle ?? '');
    fd.append('categoryId', String(v.categoryId ?? ''));
    fd.append('body', v.body);
    fd.append('publishDate', v.publishDate ?? '');
    if (this.selectedFile) fd.append('image', this.selectedFile);

    this.articlesService.create(fd).subscribe({
      next: () => { this.loading = false; this.router.navigateByUrl('/articles'); },
      error: () => { this.loading = false; this.serverError = 'Errore durante la creazione'; },
    });
  }

  onFile(event: Event): void {
    const input = event.target as HTMLInputElement;
    this.selectedFile = input.files?.[0] ?? null;
  }

  cancel(): void {
    this.router.navigateByUrl('/articles');
  }
}
