import { Component, inject } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ReactiveFormsModule, FormBuilder, Validators } from '@angular/forms';
import { Router } from '@angular/router';
import { ArticlesService } from '../../services/articles.service';

@Component({
  selector: 'app-article-create',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule],
  templateUrl: './article-create.html',
})
export class ArticleCreateComponent {

  private fb = inject(FormBuilder);
  private articlesService = inject(ArticlesService);
  private router = inject(Router);

  loading = false;
  error = '';

  form = this.fb.group({
    title: ['', [Validators.required, Validators.minLength(3)]],
    subtitle: [''],
    content: ['', [Validators.required]],
    categoryId: ['', Validators.required],
  });

  submit() {
    if (this.form.invalid) return;

    this.loading = true;
    this.error = '';

    this.articlesService.create(this.form.value).subscribe({
      next: () => {
        this.loading = false;
        this.router.navigateByUrl('/');
      },
      error: () => {
        this.loading = false;
        this.error = 'Errore durante la creazione';
      }
    });
  }
}

