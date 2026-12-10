package com.newbrowser.app

/** Protocol catalogue for the staged tunnel integration. Listing a protocol does not mean
 * that its engine is active yet; connection UI must only be enabled after engine integration.
 */
enum class TunnelProtocol(val displayName: String) {
    WIREGUARD("WireGuard"),
    SOCKS5("SOCKS5"),
    VLESS("VLESS"),
    VMESS("VMess"),
    TROJAN("Trojan"),
    SHADOWSOCKS("Shadowsocks")
}

enum class VpnProvider(val displayName: String) {
    NEW_BROWSER("New Browser VPN"),
    PROTON("Proton VPN (user-provided supported configuration)"),
    MULLVAD("Mullvad VPN (user-provided supported configuration)")
}
