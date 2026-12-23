import Foundation
import Testing
@testable import MinimumKakeibo

/// `FallbackColumnsRepository` が本命・予備の優先順位を守ることを確認する。
@Suite("FallbackColumnsRepository のフォールバック挙動")
struct FallbackColumnsRepositoryTests {

    @Test("本命が成功すれば本命の結果を返し、予備には問い合わせない")
    func primary_success_wins() async throws {
        let primaryResult: [SavingColumn] = [
            SavingColumn(id: "P1", title: "primary", summary: "p", body: "p", publishedOn: "2027-04-03")
        ]
        let fallbackResult: [SavingColumn] = [
            SavingColumn(id: "F1", title: "fallback", summary: "f", body: "f", publishedOn: "2027-04-03")
        ]
        let repo = FallbackColumnsRepository(
            primary: FakeColumnsRepository(
                fetchAll: { primaryResult },
                fetchOne: { _ in primaryResult[0] }
            ),
            fallback: FakeColumnsRepository(
                fetchAll: {
                    Issue.record("予備が呼ばれてはいけない")
                    return fallbackResult
                },
                fetchOne: { _ in
                    Issue.record("予備が呼ばれてはいけない")
                    return fallbackResult[0]
                }
            )
        )
        let got = try await repo.fetchColumns()
        #expect(got.map(\.id) == ["P1"])
    }

    @Test("本命が失敗したら予備に切り替わる")
    func fallback_on_primary_failure() async throws {
        let fallbackResult: [SavingColumn] = [
            SavingColumn(id: "F1", title: "fallback", summary: "f", body: "f", publishedOn: "2027-04-03")
        ]
        let repo = FallbackColumnsRepository(
            primary: FakeColumnsRepository(
                fetchAll: { throw ColumnsRepositoryError.transport },
                fetchOne: { _ in throw ColumnsRepositoryError.transport }
            ),
            fallback: FakeColumnsRepository(
                fetchAll: { fallbackResult },
                fetchOne: { id in fallbackResult.first { $0.id == id }! }
            )
        )
        let got = try await repo.fetchColumns()
        #expect(got.map(\.id) == ["F1"])
    }

    @Test("本命・予備が両方失敗したら予備のエラーを投げる")
    func both_fail_propagates_fallback_error() async {
        let repo = FallbackColumnsRepository(
            primary: FakeColumnsRepository(
                fetchAll: { throw ColumnsRepositoryError.transport },
                fetchOne: { _ in throw ColumnsRepositoryError.transport }
            ),
            fallback: FakeColumnsRepository(
                fetchAll: { throw ColumnsRepositoryError.notFound },
                fetchOne: { _ in throw ColumnsRepositoryError.notFound }
            )
        )
        await #expect(throws: ColumnsRepositoryError.self) {
            _ = try await repo.fetchColumns()
        }
    }
}
