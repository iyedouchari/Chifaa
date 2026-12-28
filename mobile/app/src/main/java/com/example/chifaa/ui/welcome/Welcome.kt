package com.example.chifaa.ui.welcome

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import com.example.chifaa.R

@Composable
fun Welcome(open:(String)->Unit){
    val rose=MaterialTheme.colorScheme.primary
    val shape=RoundedCornerShape(14.dp)
    val action=Modifier.fillMaxWidth().heightIn(min=56.dp)
    Surface(color=MaterialTheme.colorScheme.background){
        Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())
            .padding(horizontal=22.dp,vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally,
            verticalArrangement=Arrangement.spacedBy(15.dp,Alignment.CenterVertically)){
            Icon(painterResource(R.drawable.ic_brand),null,Modifier.size(42.dp),tint=rose)
            Text("CHIFAA",fontSize=28.sp,fontWeight=FontWeight.SemiBold,color=rose)
            Text(androidx.compose.ui.res.stringResource(R.string.brand_line),color=MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Image(
                painterResource(R.drawable.chifaa_welcome), null,
                Modifier.fillMaxWidth().aspectRatio(1526f / 860f).clip(RoundedCornerShape(18.dp))
            )
            Text(androidx.compose.ui.res.stringResource(R.string.home_title),fontWeight=FontWeight.SemiBold,fontSize=21.sp)
            Button({open("register")},action,shape=shape){Text(androidx.compose.ui.res.stringResource(R.string.create_patient),fontSize=17.sp)}
            OutlinedButton({open("login")},action,shape=shape,border=BorderStroke(1.dp,rose)){Text(androidx.compose.ui.res.stringResource(R.string.sign_in_patient),fontSize=17.sp)}
            HorizontalDivider()
            TextButton({open("staff")},action){
                Icon(painterResource(R.drawable.team),null,Modifier.size(22.dp))
                Spacer(Modifier.width(9.dp))
                Text(androidx.compose.ui.res.stringResource(R.string.staff_entry),fontSize=16.sp)
            }
        }
    }
}
