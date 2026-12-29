package com.m3vpn.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.m3vpn.app.ui.theme.M3VpnColors
import com.m3vpn.app.ui.theme.M3VpnTheme

@Preview(name = "M3 VPN — فارسی و تیره", locale = "fa", showBackground = true)
@Composable
private fun DesignSystemPreview() {
    M3VpnTheme {
        Column(
            modifier = Modifier.padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("نمونه اجزای پایه", style = MaterialTheme.typography.titleLarge)
            M3SurfaceCard {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    M3SectionTitle("وضعیت اتصال")
                    M3StatusChip("آماده اتصال", M3VpnColors.Primary)
                    M3PrimaryButton("دکمه اصلی", onClick = {})
                }
            }
        }
    }
}
