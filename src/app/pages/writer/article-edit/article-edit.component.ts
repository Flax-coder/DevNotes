import { Component } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormBuilder, FormGroup, ReactiveFormsModule, Validators } from '@angular/forms';
import { ActivatedRoute, Router, RouterModule } from '@angular/router';

import { ArticlesService } from '../../../services/articles.service';

// Se li hai già tipizzati nel progetto, usa i tuoi tipi reali:
type CategoryDto = { id: number; name: string };
type ArticleDto = {
  id: number;
  title: string;
  content: string;
  category?: { id: number; name: string } | null;
};

@Component({
  selector: 'app-article-edit',
  standalone: true,
  imports: [CommonModule, ReactiveFormsModule, RouterModule],
  templateUrl: './article-edit.component.html',
  styleUrls: ['./article-edit.component.css'],
})
export class ArticleEditComponent {
  id!: number;

  loading = true;
  saving = false;
  error = '';

  categories: CategoryDto[] = [];

  // opzionale: se vuoi permettere anche edit immagine
  file: File | null = null;

  form: FormGroup;

  constructor(
    private fb: FormBuilder,
    private route: ActivatedRoute,
    private router: Router,
    private articles: ArticlesService
  ) {
    this.form = this.fb.group({
      title: ['', [Validators.required, Validators.maxLength(160)]],
      content: ['', [Validators.required]],
      // NB: con <option value=""> arriva stringa -> la convertiamo in save()
      categoryId: ['' as string | number, [Validators.required]],
    });
  }

  ngOnInit(): void {
    this.id = Number(this.route.snapshot.paramMap.get('id'));

    this.articles.getCategories().subscribe(
      (cats: any[]) => (this.categories = cats ?? []),
      () => (this.categories = [])
    );

    this.articles.getWriterArticleById(this.id).subscribe(
      (a: any) => {
        this.form.patchValue({
          title: a.title,
          content: a.content,
          categoryId: a.category?.id ?? '',
        });
        this.loading = false;
      },
      () => {
        this.error = 'Non puoi modificare questo articolo (o non esiste).';
        this.loading = false;
      }
    );
  }

  onFileChange(ev: Event): void {
    const input = ev.target as HTMLInputElement;
    this.file = input.files && input.files.length ? input.files[0] : null;
  }

  save(): void {
    if (this.form.invalid) return;

    this.saving = true;
    this.error = '';

    const raw = this.form.getRawValue();

    const categoryId =
      raw.categoryId === '' || raw.categoryId === null || raw.categoryId === undefined
        ? null
        : Number(raw.categoryId);

    const payload = {
      title: raw.title,
      content: raw.content,
      categoryId,
    };

    this.articles.update(this.id, payload, this.file).subscribe(
      () => this.router.navigateByUrl('/writer/articles'),
      () => {
        this.error = 'Errore durante il salvataggio.';
        this.saving = false;
      }
    );
  }

  cancel(): void {
    this.router.navigateByUrl('/writer/articles');
  }
}