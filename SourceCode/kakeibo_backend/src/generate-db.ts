import { writeFileSync } from "fs";
import { join } from "path";
import { columns } from "./columns";
import type { SavingColumn } from "./types";

// 公開日の新しい順、同日ならID昇順でソートした状態で db.json に書き出す。
// json-server はこの順序をそのまま GET /columns で返す。
function sortedColumns(input: SavingColumn[]): SavingColumn[] {
  return [...input].sort((a, b) => {
    if (a.publishedOn !== b.publishedOn) {
      return a.publishedOn < b.publishedOn ? 1 : -1;
    }
    return a.id < b.id ? -1 : a.id > b.id ? 1 : 0;
  });
}

function main(): void {
  const db = { columns: sortedColumns(columns) };
  const outPath = join(__dirname, "..", "db.json");
  writeFileSync(outPath, JSON.stringify(db, null, 2) + "\n", "utf8");
  console.log(`[kakeibo_backend] wrote ${db.columns.length} columns to ${outPath}`);
}

main();
