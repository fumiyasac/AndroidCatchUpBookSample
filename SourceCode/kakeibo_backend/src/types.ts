// ミニコラムAPIが配信するドメイン型。
// クライアント側（iOS/Android）の Decodable / @Serializable と同じフィールド名で揃える。

export interface SavingColumn {
  /** 不変の識別子。URLパス（/columns/{id}）にも使う。 */
  id: string;
  /** 一覧のタップ対象になる見出し。日本語。 */
  title: string;
  /** 一覧行の2行目に表示する要約。120字以内目安。 */
  summary: string;
  /** 本文（プレーンテキスト、改行は \n）。 */
  body: string;
  /** 公開日。ISO-8601 の YYYY-MM-DD（取引日と同形式）。 */
  publishedOn: string;
}
