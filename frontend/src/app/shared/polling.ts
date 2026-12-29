import { DestroyRef, inject } from '@angular/core';

/** Relance une tâche tant que l'écran est affiché. À appeler dans un constructeur. Une erreur n'arrête pas la suite. */
export function pollWhileVisible(task: () => Promise<unknown>, everyMs: number): void {
  let timer: ReturnType<typeof setTimeout>;
  let stopped = false;
  const tick = async () => {
    if (!document.hidden) await task().catch(() => undefined);
    if (!stopped) timer = setTimeout(tick, everyMs);
  };
  timer = setTimeout(tick, everyMs);
  inject(DestroyRef).onDestroy(() => {
    stopped = true;
    clearTimeout(timer);
  });
}
