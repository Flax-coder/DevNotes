import { Component, Input, OnChanges } from '@angular/core';
import { MarkdownMode, renderMarkdown } from '../../utils/markdown';

/**
 * Mostra un testo Markdown come HTML sicuro (vedi utils/markdown.ts).
 * Uso: <app-markdown [source]="article.body"></app-markdown>
 *      <app-markdown [source]="comment.body" mode="basic"></app-markdown>
 */
@Component({
  selector: 'app-markdown',
  standalone: true,
  // display:block + min-width:0: il contenuto (es. codice lungo) scorre dentro, non allarga la pagina
  styles: [':host { display: block; min-width: 0; max-width: 100%; }'],
  template: `<div class="markdown" [class.markdown--basic]="mode === 'basic'" [innerHTML]="html"></div>`,
})
export class MarkdownComponent implements OnChanges {
  @Input() source: string | null | undefined = '';
  @Input() mode: MarkdownMode = 'full';

  html = '';

  // Si ricalcola solo quando cambia il testo (non a ogni ciclo di change detection).
  ngOnChanges(): void {
    this.html = renderMarkdown(this.source, this.mode);
  }
}
