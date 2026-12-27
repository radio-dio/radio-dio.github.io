/* 마이크 소리를 16kHz 16비트로 바꿔 40ms씩 보낸다 */
class Mic extends AudioWorkletProcessor {
  constructor() { super(); this.r = sampleRate / 16000; this.pos = 0; this.acc = 0; this.cnt = 0; this.out = new Int16Array(640); this.n = 0; this.sq = 0; }
  process(inputs) {
    const x = inputs[0] && inputs[0][0];
    if (!x) return true;
    for (let i = 0; i < x.length; i++) {
      this.acc += x[i]; this.cnt++; this.pos++;
      if (this.pos >= this.r) {
        this.pos -= this.r;
        const v = Math.max(-1, Math.min(1, this.acc / this.cnt)); this.acc = 0; this.cnt = 0;
        this.out[this.n++] = v * 32767; this.sq += v * v;
        if (this.n === 640) {
          const pcm = this.out.slice();
          this.port.postMessage({pcm: pcm.buffer, rms: Math.sqrt(this.sq / 640)}, [pcm.buffer]);
          this.n = 0; this.sq = 0;
        }
      }
    }
    return true;
  }
}
registerProcessor('mic', Mic);
