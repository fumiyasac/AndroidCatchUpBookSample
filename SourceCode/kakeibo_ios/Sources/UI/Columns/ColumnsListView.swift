import SwiftUI

/// ミニコラム一覧画面。読み込み中・0件・失敗・成功の4状態を区別する。
/// Repository は Composition Root（`MinimumKakeiboApp`）で合成された
/// `FallbackColumnsRepository` が Environment 経由で届く。
struct ColumnsListView: View {
    @Environment(\.columnsRepository) private var repository
    @State private var viewModel: ColumnsViewModel?

    var body: some View {
        NavigationStack {
            Group {
                if let viewModel {
                    content(viewModel: viewModel)
                } else {
                    ProgressView()
                }
            }
            .background(OliveGreen.background)
            .navigationTitle("ミニコラム")
            .task {
                if viewModel == nil, let repository {
                    viewModel = ColumnsViewModel(repository: repository)
                    await viewModel?.reload()
                }
            }
        }
    }

    @ViewBuilder
    private func content(viewModel: ColumnsViewModel) -> some View {
        switch viewModel.state {
        case .loading:
            ProgressView("読み込み中…")
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        case .empty:
            emptyState(retry: { Task { await viewModel.reload() } })
        case .failed(let message):
            failedState(message: message, retry: { Task { await viewModel.reload() } })
        case .loaded(let columns):
            List(columns) { column in
                NavigationLink(value: column) {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(column.title).font(.headline).foregroundStyle(OliveGreen.primary)
                        Text(column.summary).font(.subheadline).foregroundStyle(.secondary).lineLimit(2)
                        Text(column.publishedOn).font(.caption2).foregroundStyle(.tertiary)
                    }
                    .padding(.vertical, 4)
                }
            }
            .listStyle(.insetGrouped)
            .scrollContentBackground(.hidden)
            .refreshable { await viewModel.reload() }
            .navigationDestination(for: SavingColumn.self) { column in
                ColumnDetailView(column: column)
            }
        }
    }

    private func emptyState(retry: @escaping () -> Void) -> some View {
        VStack(spacing: 12) {
            Image(systemName: "newspaper").font(.system(size: 36)).foregroundStyle(OliveGreen.selection)
            Text("まだ記事がありません。").font(.callout).foregroundStyle(.secondary)
            Button("再読み込み", action: retry).buttonStyle(.bordered).tint(OliveGreen.primary)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }

    private func failedState(message: String, retry: @escaping () -> Void) -> some View {
        VStack(spacing: 12) {
            Image(systemName: "wifi.exclamationmark").font(.system(size: 36)).foregroundStyle(OliveGreen.expense)
            Text("読み込みに失敗しました").font(.headline)
            Text(message).font(.caption).foregroundStyle(.secondary).multilineTextAlignment(.center).padding(.horizontal)
            Button("再試行", action: retry).buttonStyle(.borderedProminent).tint(OliveGreen.primary)
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
    }
}

/// 記事本文。プレーンテキストを行間付きで表示。
struct ColumnDetailView: View {
    let column: SavingColumn

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(column.title).font(.title2).fontWeight(.semibold)
                Text(column.publishedOn).font(.caption).foregroundStyle(.secondary)
                Text(column.summary).font(.subheadline).foregroundStyle(OliveGreen.primary)
                Text(column.body).font(.body).lineSpacing(6)
            }
            .padding()
        }
        .background(OliveGreen.background)
        .navigationTitle("記事")
        .navigationBarTitleDisplayMode(.inline)
    }
}
