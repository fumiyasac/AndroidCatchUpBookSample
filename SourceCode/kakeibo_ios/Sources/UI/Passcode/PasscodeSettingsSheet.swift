import SwiftUI

/// パスコードの有効化・変更・無効化を1つのシートにまとめた設定画面。
/// TOP 画面の歯車ボタンから呼ばれる。
struct PasscodeSettingsSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Bindable var gate: PasscodeGate

    @State private var mode: Mode
    @State private var currentPin = ""
    @State private var newPin1 = ""
    @State private var newPin2 = ""
    @State private var errorMessage: String?
    @State private var infoMessage: String?

    enum Mode { case enable, change, disable }

    init(gate: PasscodeGate) {
        self._gate = Bindable(gate)
        self._mode = State(initialValue: gate.store.isEnabled() ? .change : .enable)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section("現在の状態") {
                    Text(gate.store.isEnabled() ? "有効（起動時と復帰時にロック）" : "無効")
                }

                if gate.store.isEnabled() {
                    Section("操作") {
                        Picker("", selection: $mode) {
                            Text("変更").tag(Mode.change)
                            Text("無効化").tag(Mode.disable)
                        }
                        .pickerStyle(.segmented)
                    }

                    Section("現在のパスコード") {
                        pinField(text: $currentPin, placeholder: "6桁")
                    }
                }

                if mode == .enable || mode == .change {
                    Section("新しいパスコード（6桁）") {
                        pinField(text: $newPin1, placeholder: "6桁")
                        pinField(text: $newPin2, placeholder: "もう一度")
                    }
                }

                if let errorMessage {
                    Section { Text(errorMessage).foregroundStyle(OliveGreen.expense) }
                }
                if let infoMessage {
                    Section { Text(infoMessage).foregroundStyle(OliveGreen.income) }
                }
            }
            .navigationTitle("パスコード設定")
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("閉じる") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(primaryButtonLabel, action: apply).tint(OliveGreen.primary)
                }
            }
        }
    }

    private var primaryButtonLabel: String {
        switch mode {
        case .enable:  return "設定する"
        case .change:  return "変更する"
        case .disable: return "無効化する"
        }
    }

    @ViewBuilder
    private func pinField(text: Binding<String>, placeholder: String) -> some View {
        SecureField(placeholder, text: text)
            .keyboardType(.numberPad)
            .textContentType(.oneTimeCode)
            .multilineTextAlignment(.center)
            .font(.title3.monospaced())
            .onChange(of: text.wrappedValue) { _, new in
                let digits = String(new.unicodeScalars.filter { CharacterSet.decimalDigits.contains($0) }.prefix(6))
                if digits != new { text.wrappedValue = digits }
            }
    }

    private func apply() {
        errorMessage = nil
        infoMessage = nil
        do {
            switch mode {
            case .enable:
                try requireNewPinsMatch()
                try gate.store.enable(pin: newPin1)
                infoMessage = "パスコードを設定しました。"
            case .change:
                try requireNewPinsMatch()
                try gate.store.change(currentPin: currentPin, newPin: newPin1)
                infoMessage = "パスコードを変更しました。"
            case .disable:
                try gate.store.disable(currentPin: currentPin)
                infoMessage = "パスコードを無効化しました。"
            }
            gate.reevaluate()
            currentPin = ""
            newPin1 = ""
            newPin2 = ""
        } catch let e as PasscodeStoreError {
            errorMessage = e.errorDescription
        } catch {
            errorMessage = "予期しないエラー: \(error.localizedDescription)"
        }
    }

    private func requireNewPinsMatch() throws {
        guard PasscodeInputValidator.isValid(newPin1) else {
            throw PasscodeStoreError.invalidPin
        }
        guard newPin1 == newPin2 else {
            throw PasscodeStoreError.persistence("新しいパスコードが一致しません。")
        }
    }
}
