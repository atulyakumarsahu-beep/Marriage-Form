package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.MarriageRegistration
import com.example.domain.DeclarationFormatter
import com.example.ui.theme.TinosSerifFamily
import java.io.File

private val CertInk = Color(0xFF1A1A1A)
private val CertHighlight = Color(0xFFFFF59D)

/**
 * Exact single-page A4 visual representation matching the 95.docx master template.
 */
@Composable
fun CertificateCanvasPreview(
    record: MarriageRegistration,
    showTemplateHighlights: Boolean = false,
    modifier: Modifier = Modifier
) {
    val hlBg = if (showTemplateHighlights) CertHighlight else Color.Transparent

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(595f / 842f),
        color = Color.White,
        shadowElevation = 6.dp,
        shape = RoundedCornerShape(2.dp)
    ) {
        // Outer double-line border
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp)
                .border(BorderStroke(2.dp, CertInk))
                .padding(3.dp)
                .border(BorderStroke(0.9.dp, CertInk))
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Government Emblem
                Image(
                    painter = painterResource(id = R.drawable.img_govt_emblem),
                    contentDescription = "Government Emblem",
                    modifier = Modifier.size(44.dp),
                    contentScale = ContentScale.Fit
                )
                Spacer(modifier = Modifier.height(3.dp))

                Text(
                    text = DeclarationFormatter.OFFICE_HEADER,
                    fontFamily = TinosSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = CertInk,
                    textAlign = TextAlign.Center,
                    lineHeight = 13.sp
                )
                Text(
                    text = DeclarationFormatter.ACT_SUBTITLE,
                    fontFamily = TinosSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    color = CertInk,
                    textAlign = TextAlign.Center,
                    lineHeight = 11.sp
                )
                Text(
                    text = DeclarationFormatter.DISTRICT_STATE_HEADER,
                    fontFamily = TinosSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    color = CertInk,
                    textAlign = TextAlign.Center,
                    lineHeight = 11.sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                // Top Registration No & Date row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Regd. No. ") }
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = hlBg)) {
                                append(record.registrationNumber)
                            }
                        },
                        fontFamily = TinosSerifFamily,
                        fontSize = 8.5.sp,
                        color = CertInk
                    )
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Date: ") }
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = hlBg)) {
                                append(record.registrationDateDot())
                            }
                        },
                        fontFamily = TinosSerifFamily,
                        fontSize = 8.5.sp,
                        color = CertInk
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = DeclarationFormatter.CERTIFICATE_HEADING,
                    fontFamily = TinosSerifFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    textDecoration = TextDecoration.Underline,
                    color = CertInk,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(7.dp))

                // Two-column Groom & Bride table with vertical divider
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                ) {
                    // GROOM Column
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.5.dp)
                    ) {
                        Text(
                            text = "GROOM",
                            fontFamily = TinosSerifFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            textDecoration = TextDecoration.Underline,
                            color = CertInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        CertFieldLine("Name: ", record.groomName, boldValue = true, highlightBg = hlBg)
                        CertFieldLine("Father's Name: ", record.groomFatherName, highlightBg = hlBg)
                        Text(
                            text = record.groomAgeDisplay(),
                            fontFamily = TinosSerifFamily,
                            fontSize = 7.5.sp,
                            lineHeight = 9.5.sp,
                            color = CertInk,
                            modifier = Modifier.background(hlBg)
                        )
                        CertFieldLine("Village: ", record.groomVillage, highlightBg = hlBg)
                        CertFieldLine("Post Office: ", record.groomPostOffice, highlightBg = hlBg)
                        CertFieldLine("Police Station: ", record.groomPoliceStation, highlightBg = hlBg)
                        CertFieldLine("District: ", record.groomDistrict, highlightBg = hlBg)
                    }

                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 0.9.dp,
                        color = CertInk
                    )

                    // BRIDE Column (Name, Village, PO, PS are fixed non-highlighted)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.5.dp)
                    ) {
                        Text(
                            text = "BRIDE",
                            fontFamily = TinosSerifFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            textDecoration = TextDecoration.Underline,
                            color = CertInk,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        CertFieldLine(
                            label = "Name: ",
                            value = DeclarationFormatter.FIXED_BRIDE_BLOCK_NAME,
                            boldValue = true,
                            highlightBg = Color.Transparent
                        )
                        CertFieldLine("Father's Name: ", record.brideFatherName, highlightBg = hlBg)
                        Text(
                            text = record.brideAgeDisplay(),
                            fontFamily = TinosSerifFamily,
                            fontSize = 7.5.sp,
                            lineHeight = 9.5.sp,
                            color = CertInk,
                            modifier = Modifier.background(hlBg)
                        )
                        CertFieldLine("Village: ", DeclarationFormatter.FIXED_BRIDE_VILLAGE, highlightBg = Color.Transparent)
                        CertFieldLine("Post Office: ", DeclarationFormatter.FIXED_BRIDE_POST_OFFICE, highlightBg = Color.Transparent)
                        CertFieldLine("Police Station: ", DeclarationFormatter.FIXED_BRIDE_POLICE_STATION, highlightBg = Color.Transparent)
                        CertFieldLine("District: ", record.brideDistrict, highlightBg = hlBg)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Centered Passport Photo Placeholder Box
                val photoFile = record.photoPath?.let(::File)?.takeIf { it.exists() && it.isFile }
                Box(
                    modifier = Modifier
                        .width(56.dp)
                        .height(72.dp)
                        .border(BorderStroke(0.9.dp, CertInk))
                        .background(Color(0xFFF4F5F7)),
                    contentAlignment = Alignment.Center
                ) {
                    if (photoFile != null) {
                        Image(
                            painter = rememberAsyncImagePainter(photoFile),
                            contentDescription = "Passport Photograph",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = "PASSPORT\nPHOTO",
                            fontFamily = TinosSerifFamily,
                            fontSize = 6.5.sp,
                            lineHeight = 8.sp,
                            color = Color(0xFF6B7280),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Date of Marriage: ") }
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = hlBg)) {
                            append(record.marriageDateOrdinal())
                        }
                    },
                    fontFamily = TinosSerifFamily,
                    fontSize = 8.5.sp,
                    color = CertInk,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(7.dp))

                // Exact Marriage Declaration
                val cleanGroom = DeclarationFormatter.sanitizeGroomNameForDeclaration(record.groomName)
                val cleanBride = DeclarationFormatter.sanitizeBrideNameForDeclaration(record.brideDeclarationName)
                Text(
                    text = buildAnnotatedString {
                        append("Certified that, Sri. ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = hlBg)) {
                            append(cleanGroom)
                        }
                        append(" has duly been married with all rites, rituals, custom & usages under Hindu Marriage system to Smt. ")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = hlBg)) {
                            append(cleanBride)
                        }
                        append(" on dt.")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = hlBg)) {
                            append(record.marriageDateOrdinal())
                        }
                        append(" provision/s- 8 of Hindu Marriage Act- 1955/ Orissa Hindu Marriage registration Rules 1960& registered in this Office vide Regd. No.")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = hlBg)) {
                            append(record.registrationNumber)
                        }
                        append(" on dt.")
                        withStyle(SpanStyle(fontWeight = FontWeight.Bold, background = hlBg)) {
                            append(record.registrationDateDot())
                        }
                    },
                    fontFamily = TinosSerifFamily,
                    fontSize = 8.sp,
                    lineHeight = 11.5.sp,
                    color = CertInk,
                    textAlign = TextAlign.Justify,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.weight(1f))

                // Registrar Designation & Signature Area
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = DeclarationFormatter.REGISTRAR_DESIGNATION,
                        fontFamily = TinosSerifFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.5.sp,
                        color = CertInk
                    )
                    Text(
                        text = DeclarationFormatter.REGISTRAR_OFFICE,
                        fontFamily = TinosSerifFamily,
                        fontSize = 8.sp,
                        color = CertInk
                    )
                    Text(
                        text = DeclarationFormatter.REGISTRAR_DISTRICT,
                        fontFamily = TinosSerifFamily,
                        fontSize = 8.sp,
                        color = CertInk
                    )
                }
            }
        }
    }
}

@Composable
private fun CertFieldLine(
    label: String,
    value: String,
    boldValue: Boolean = false,
    highlightBg: Color
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(label) }
            withStyle(
                SpanStyle(
                    fontWeight = if (boldValue) FontWeight.Bold else FontWeight.Normal,
                    background = highlightBg
                )
            ) {
                append(value)
            }
        },
        fontFamily = TinosSerifFamily,
        fontSize = 8.sp,
        lineHeight = 10.sp,
        color = CertInk
    )
}
