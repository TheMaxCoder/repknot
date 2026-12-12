// Synthetic test bridge to the Python replay. Never invoke the live exporter.
import { type Batch, InvalidSnapshot, refreshViews } from "./refresh.ts";

const cases: Batch[] = await new Response(Deno.stdin.readable).json();
console.log(JSON.stringify(cases.map((batch) => {
  try {
    return refreshViews(batch);
  } catch (error) {
    if (!(error instanceof InvalidSnapshot)) throw error;
    return null;
  }
})));
