import Foundation
import CryptoKit

/// パスコードのソルト付きハッシュ。
/// - ハッシュ: SHA-256(salt || pin)、hex 文字列で保存
/// - ソルト: 16 バイトのランダム値、hex 文字列で保存
///
/// PIN 平文を保存・ログ出力しないための「検証値」を作る。
/// Keychain に保存するのはこのハッシュと salt だけ。有効かどうかは、保存された値の有無で判定する。
enum PasscodeHasher {

    static let saltByteLength = 16

    /// ソルトを生成する。
    static func makeSalt() -> String {
        var bytes = [UInt8](repeating: 0, count: saltByteLength)
        _ = SecRandomCopyBytes(kSecRandomDefault, bytes.count, &bytes)
        return bytes.map { String(format: "%02x", $0) }.joined()
    }

    /// `salt`（hex 文字列）を戻したバイト列の後ろに PIN を連結し、SHA-256 ハッシュを hex 文字列で返す。
    static func hash(pin: String, salt: String) -> String {
        var data = Data()
        if let saltBytes = hexToBytes(salt) {
            data.append(contentsOf: saltBytes)
        }
        data.append(contentsOf: Array(pin.utf8))
        let digest = SHA256.hash(data: data)
        return digest.map { String(format: "%02x", $0) }.joined()
    }

    private static func hexToBytes(_ hex: String) -> [UInt8]? {
        guard hex.count % 2 == 0 else { return nil }
        var result: [UInt8] = []
        var index = hex.startIndex
        while index < hex.endIndex {
            let next = hex.index(index, offsetBy: 2)
            guard let b = UInt8(hex[index..<next], radix: 16) else { return nil }
            result.append(b)
            index = next
        }
        return result
    }
}

/// PIN 入力バリデーション。半角数字 6 桁のみ受理。
enum PasscodeInputValidator {
    static let digits = 6

    static func isValid(_ raw: String) -> Bool {
        guard raw.count == digits else { return false }
        return raw.allSatisfy { $0.isASCII && $0.isNumber }
    }
}
