import XCTest
@testable import MinimumKakeibo

@MainActor
final class ColumnsViewModelTests: XCTestCase {

    /// 公開日降順→ID昇順。期待IDは共通テストデータから引く。
    /// 並び替えは Repository 側の責務になったため、Fake Repository が
    /// 内部で `ColumnsSorter.sortedForDisplay` を適用して返すことを検証する。
    func test_Repositoryが公開日降順ID昇順に並び替えて返す() async throws {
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
            XCTFail("loaded にならなかった: \(vm.state)")
            return
        }
        XCTAssertEqual(got.map(\.id), expectedIds)
    }

    /// ドメインの並び替え関数そのものの検証（Repository 実装に依存しない）。
    func test_ColumnsSorterは共通テストの期待順に並べる() throws {
        let fixture = try TestCaseLoader.load()
        let shuffled: [SavingColumn] = [
            SavingColumn(id: "C003", title: "t3", summary: "s3", body: "b3", publishedOn: "2027-02-20"),
            SavingColumn(id: "C001", title: "t1", summary: "s1", body: "b1", publishedOn: "2027-03-28"),
            SavingColumn(id: "C005", title: "t5", summary: "s5", body: "b5", publishedOn: "2027-01-24"),
            SavingColumn(id: "C002", title: "t2", summary: "s2", body: "b2", publishedOn: "2027-03-14"),
            SavingColumn(id: "C004", title: "t4", summary: "s4", body: "b4", publishedOn: "2027-02-05")
        ]
        XCTAssertEqual(
            ColumnsSorter.sortedForDisplay(shuffled).map(\.id),
            fixture.cases.columnsOrder.expectedIdsInDisplayOrder
        )
    }

    func test_0件なら_empty_状態になる() async {
        let repo = FakeColumnsRepository(
            fetchAll: { [] },
            fetchOne: { _ in throw ColumnsRepositoryError.notFound }
        )
        let vm = ColumnsViewModel(repository: repo)
        await vm.reload()
        XCTAssertEqual(vm.state, .empty)
    }

    func test_失敗時は_failed_でエラーメッセージを持つ_再試行でloadedに戻れる() async {
        var callCount = 0
        let successPayload: [SavingColumn] = [
            SavingColumn(id: "C001", title: "t", summary: "s", body: "b", publishedOn: "2027-03-28")
        ]
        let repo = FakeColumnsRepository(
            fetchAll: {
                callCount += 1
                if callCount == 1 { throw ColumnsRepositoryError.transport }
                return successPayload
            },
            fetchOne: { _ in throw ColumnsRepositoryError.notFound }
        )
        let vm = ColumnsViewModel(repository: repo)
        await vm.reload()
        if case .failed(let message) = vm.state {
            XCTAssertFalse(message.isEmpty)
        } else {
            XCTFail("failed にならなかった: \(vm.state)")
        }
        await vm.reload()
        if case .loaded(let got) = vm.state {
            XCTAssertEqual(got.map(\.id), ["C001"])
        } else {
            XCTFail("再試行で loaded にならなかった: \(vm.state)")
        }
    }
}
