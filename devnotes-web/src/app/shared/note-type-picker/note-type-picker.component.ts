import { ChangeDetectionStrategy, Component, forwardRef, input, signal } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR } from '@angular/forms';

import { DEFAULT_NOTE_TYPE, NOTE_TYPES, NoteType } from '../../models/note-type';

/**
 * Scelta del tipo di nota come gruppo di "pillole" (radio button veri, quindi frecce e Tab funzionano).
 * Si usa con formControlName, come un normale campo.
 */
@Component({
  selector: 'app-note-type-picker',
  standalone: true,
  changeDetection: ChangeDetectionStrategy.OnPush,
  templateUrl: './note-type-picker.component.html',
  styleUrl: './note-type-picker.component.css',
  providers: [{ provide: NG_VALUE_ACCESSOR, useExisting: forwardRef(() => NoteTypePickerComponent), multi: true }],
})
export class NoteTypePickerComponent implements ControlValueAccessor {
  /** Nome del gruppo radio: deve essere unico nella pagina. */
  readonly name = input('noteType');

  readonly types = NOTE_TYPES;
  readonly value = signal<NoteType>(DEFAULT_NOTE_TYPE);
  readonly disabled = signal(false);

  private onChange: (v: NoteType) => void = () => {};
  onTouched: () => void = () => {};

  readonly hint = () => this.types.find((t) => t.type === this.value())?.hint ?? '';

  select(type: NoteType): void {
    this.value.set(type);
    this.onChange(type);
  }

  writeValue(v: NoteType | null): void {
    this.value.set(v ?? DEFAULT_NOTE_TYPE);
  }
  registerOnChange(fn: (v: NoteType) => void): void {
    this.onChange = fn;
  }
  registerOnTouched(fn: () => void): void {
    this.onTouched = fn;
  }
  setDisabledState(d: boolean): void {
    this.disabled.set(d);
  }
}
