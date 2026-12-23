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
  const ordered = sortedColumns(columns);

  // 1) JSON Server 用の db.json（json-server はこのスキーマを期待する）
  const dbPath = join(__dirname, "..", "db.json");
  writeFileSync(dbPath, JSON.stringify({ columns: ordered }, null, 2) + "\n", "utf8");
  console.log(`[kakeibo_backend] wrote ${ordered.length} columns to ${dbPath}`);

  // 2) 両 OS のアプリにバンドルするモック JSON（配列そのもの）
  //    実機など backend にアクセスできない環境で ColumnsRepository が
  //    HTTP の失敗からフォールバックして読み込む。
  const mockPath = join(__dirname, "..", "..", "mock-columns.json");
  writeFileSync(mockPath, JSON.stringify(ordered, null, 2) + "\n", "utf8");
  console.log(`[kakeibo_backend] wrote ${ordered.length} columns to ${mockPath}`);
}

main();
