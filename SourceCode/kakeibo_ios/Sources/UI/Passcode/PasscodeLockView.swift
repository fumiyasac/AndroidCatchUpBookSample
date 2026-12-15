import SwiftUI

/// 全画面を覆うロック画面。SecureField に6桁入力させ、一致で解除。
struct PasscodeLockView: View {
    @Bindable var gate: PasscodeGate
    @State private var pin: String = ""
    @FocusState private var focused: Bool

    var body: some View {
        ZStack {
            OliveGreen.background.ignoresSafeArea()
            VStack(spacing: 24) {
                Image(systemName: "lock.fill")
                    .font(.system(size: 56))
                    .foregroundStyle(OliveGreen.primary)
                Text("パスコードを入力").font(.title3).fontWeight(.semibold)
                Text("ミニマム家計簿を開くには6桁のパスコードを入力してください。")
                    .font(.footnote).foregroundStyle(.secondary)
                    .multilineTextAlignment(.center)
                    .padding(.horizontal)

                SecureField("••••••", text: $pin)
                    .keyboardType(.numberPad)
                    .textContentType(.oneTimeCode)
                    .multilineTextAlignment(.center)
                    .font(.system(size: 28, weight: .semibold, design: .monospaced))
                    .focused($focused)
                    .padding(.horizontal, 32)
                    .onChange(of: pin) { _, newValue in
                        let filtered = String(newValue.unicodeScalars.filter { CharacterSet.decimalDigits.contains($0) })
                        if filtered != newValue { pin = filtered }
                        if filtered.count == PasscodeInputValidator.digits {
                            gate.tryUnlock(with: filtered)
                            pin = ""
                        }
                    }

                if case .locked(let message?) = gate.state {
                    Text(message).font(.callout).foregroundStyle(OliveGreen.expense)
                }
                Spacer()
            }
            .padding(.top, 80)
        }
        .onAppear { focused = true }
    }
}
