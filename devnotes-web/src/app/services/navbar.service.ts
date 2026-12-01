import { Injectable } from '@angular/core';
import { BehaviorSubject } from 'rxjs';

@Injectable({
  providedIn: 'root'
})
export class NavbarService {

  private pendingCountSubject = new BehaviorSubject<number>(0);

  pendingCount$ = this.pendingCountSubject.asObservable();

  setPendingCount(count: number) {
    this.pendingCountSubject.next(count);
  }

}