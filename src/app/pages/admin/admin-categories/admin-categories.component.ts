import { Component, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AdminCategoriesService, CategoryDto } from '../../../services/admin-categories.service';

@Component({
  selector: 'app-admin-categories',
  standalone: true,
  imports: [CommonModule],
  templateUrl: './admin-categories.component.html',
  styleUrl: './admin-categories.component.css',
})
export class AdminCategoriesComponent implements OnInit {
  categories: CategoryDto[] = [];
  loading = false;
  error: string | null = null;

  constructor(private adminCategories: AdminCategoriesService) {}

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.error = null;

    this.adminCategories.getCategories().subscribe({
      next: (data) => { this.categories = data; this.loading = false; },
      error: () => { this.error = 'Errore nel caricamento categorie.'; this.loading = false; }
    });
  }

  deleteCategory(id: number, name: string): void {
    const sure = confirm(`Eliminare la categoria "${name}"?`);
    if (!sure) return;

    this.adminCategories.deleteCategory(id).subscribe({
      next: () => this.categories = this.categories.filter(c => c.id !== id),
      error: () => this.error = 'Errore nell’eliminazione categoria.',
    });
  }
}