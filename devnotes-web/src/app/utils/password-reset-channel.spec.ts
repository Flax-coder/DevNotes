import { announcePasswordReset, listenForPasswordReset } from './password-reset-channel';

describe('password-reset-channel', () => {
  it('avvisa le altre schede quando la password è stata cambiata', async () => {
    const received = new Promise<void>((resolve) => {
      const stop = listenForPasswordReset(() => {
        stop();
        resolve();
      });
    });

    announcePasswordReset();

    await received; // se il messaggio non arriva il test va in timeout
  });

  it('dopo aver smesso di ascoltare non chiama più', async () => {
    let calls = 0;
    const stop = listenForPasswordReset(() => calls++);
    stop();

    announcePasswordReset();
    await new Promise((r) => setTimeout(r, 50));

    expect(calls).toBe(0);
  });
});
