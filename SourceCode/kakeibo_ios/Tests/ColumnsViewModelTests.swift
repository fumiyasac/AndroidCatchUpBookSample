import Foundation
import Testing
@testable import MinimumKakeibo

@MainActor
@Suite("ミニコラム一覧 ViewModel")
struct ColumnsViewModelTests {

    /// 公開日降順→ID昇順。期待IDは共通テストデータから引く。
    /// 並べ替えは Repository の責務なので、Fake も `ColumnsSorter.sortedForDisplay` を適用して返す。
    /// ViewModel が、その順序のまま状態へ反映することを検証する。
    @Test("Repositoryが公開日降順ID昇順に並び替えて返す")
    func repository_returns_sorted() async throws {
        let fixture = try TestCaseLoader.load()
        let expectedIds = fixture.cases.columnsOrder.expectedIdsInDisplayOrder

        let shuffled: [SavingColumn] = [
            SavingColumn(id: "C003", title: "t3", summary: "s3", body: "b3", publishedOn: "2027-02-20"),
            SavingColumn(id: "C001", title: "t1", summary: "s1", body: "b1", publishedOn: "2027-03-28"),
            SavingColumn(id: "C005", title: "t5", summary: "s5", body: "b5", publishedOn: "2027-01-24"),
            SavingColumn(id: "C002", title: "t2", summary: "s2", body: "b2", publishedOn: "2027-03-14"),
            SavingColumn(id: "C004", title: "t4", summary: "s4", body: "b4", publishedOn: "2027-02-05")
        ]
        // Fake は「Repository の責務（並び替え）」も再現する。
        let repo = FakeColumnsRepository(
            fetchAll: { ColumnsSorter.sortedForDisplay(shuffled) },
            fetchOne: { id in shuffled.first { $0.id == id }! }
        )
        let vm = ColumnsViewModel(repository: repo)
        await vm.reload()
        guard case .loaded(let got) = vm.state else {
            Issue.record("loaded にならなかった: \(vm.state)")
            return
        }
        #expect(got.map(\.id) == expectedIds)
    }

    /// ドメインの並び替え関数そのものの検証（Repository 実装に依存しない）。
    @Test("ColumnsSorterは共通テストの期待順に並べる")
    func columns_sorter_matches_fixture() throws {
        let fixture = try TestCaseLoader.load()
        let shuffled: [SavingColumn] = [
            SavingColumn(id: "C003", title: "t3", summary: "s3", body: "b3", publishedOn: "2027-02-20"),
            SavingColumn(id: "C001", title: "t1", summary: "s1", body: "b1", publishedOn: "2027-03-28"),
            SavingColumn(id: "C005", title: "t5", summary: "s5", body: "b5", publishedOn: "2027-01-24"),
            SavingColumn(id: "C002", title: "t2", summary: "s2", body: "b2", publishedOn: "2027-03-14"),
            SavingColumn(id: "C004", title: "t4", summary: "s4", body: "b4", publishedOn: "2027-02-05")
        ]
        #expect(
            ColumnsSorter.sortedForDisplay(shuffled).map(\.id)
            == fixture.cases.columnsOrder.expectedIdsInDisplayOrder
        )
    }

    @Test("0件なら empty 状態になる")
    func empty_returns_empty_state() async {
        let repo = FakeColumnsRepository(
            fetchAll: { [] },
            fetchOne: { _ in throw ColumnsRepositoryError.notFound }
        )
        let vm = ColumnsViewModel(repository: repo)
        await vm.reload()
        #expect(vm.state == .empty)
    }

    @Test("失敗時は failed でエラーメッセージを持ち_再試行で loaded に戻れる")
    func failed_then_retry_recovers() async {
        // `@Sendable` クロージャから書き換えられるよう、小さな actor にカウンタを閉じ込める。
        let counter = CallCounter()
        let successPayload: [SavingColumn] = [
            SavingColumn(id: "C001", title: "t", summary: "s", body: "b", publishedOn: "2027-03-28")
        ]
        let repo = FakeColumnsRepository(
            fetchAll: {
                let n = await counter.increment()
                if n == 1 { throw ColumnsRepositoryError.transport }
                return successPayload
            },
            fetchOne: { _ in throw ColumnsRepositoryError.notFound }
        )
        let vm = ColumnsViewModel(repository: repo)
        await vm.reload()
        if case .failed(let message) = vm.state {
            #expect(!message.isEmpty)
        } else {
            Issue.record("failed にならなかった: \(vm.state)")
        }
        await vm.reload()
        if case .loaded(let got) = vm.state {
            #expect(got.map(\.id) == ["C001"])
        } else {
            Issue.record("再試行で loaded にならなかった: \(vm.state)")
        }
    }
}

/// `@Sendable` クロージャから安全にインクリメントできる小さな actor。
private actor CallCounter {
    private var value: Int = 0
    func increment() -> Int {
        value += 1
        return value
    }
}
