package com.example.cineai.util

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.cineai.theme.*

object LegalDocuments {
    const val POLICY_VERSION = "v1.2"
    const val EFFECTIVE_DATE = "November 2026"
    const val CONTACT_EMAIL = "cinemora2027@gmail.com"

    val TERMS_AND_CONDITIONS = """
        CINEMORA TERMS & CONDITIONS
        Effective: $EFFECTIVE_DATE

        1. WELCOME TO CINEMORA
        CineMora is an independent cinema platform built for filmmakers and passionate viewers. By using CineMora, you agree to these simple terms.

        2. ELIGIBILITY & AGE REQUIREMENTS
        • You must be at least 13 years of age to register and use CineMora.
        • Minors under 18 must have parental or guardian permission.
        • Adult-classified ("A") films are strictly restricted to viewers aged 18 and older, and are hidden from minors.

        3. FILMMAKER OWNERSHIP & RIGHTS
        • You own 100% of your film. CineMora claims no ownership of your intellectual property.
        • By submitting a film, you grant CineMora permission to stream and showcase your work to our community.
        • You confirm that you created or have full permission to use all music, visuals, and audio in your film.
        • All approved films include the CineMora HD intro bumper at the beginning.

        4. COMMUNITY CONDUCT
        • Keep comments and reviews respectful and constructive.
        • No harassment, hate speech, spam, scam links, or harmful material.
        • Any AI-assisted creation should be marked transparently.

        5. CONTENT REPORTING & FAST TAKEDOWN
        • We respect original creators and intellectual property. If any film includes your work without permission or violates community policies, tap "Report" on the movie details page or email us directly at $CONTACT_EMAIL. We review and resolve reports within 24–48 hours.

        6. ACCOUNT DELETION & PRIVACY
        • You can permanently delete your account and profile data at any time from Settings in the CineMora app.

        7. CONTACT US
        • Have questions or feedback? Contact us directly at $CONTACT_EMAIL.
    """.trimIndent()

    val PRIVACY_POLICY = """
        CINEMORA PRIVACY POLICY
        Effective: $EFFECTIVE_DATE

        1. OUR PRIVACY PROMISE
        We built CineMora to let you enjoy cinema peacefully. We do not sell your personal data, and we do not track you across third-party websites.

        2. WHAT WE COLLECT
        • Your profile: Display name, email, profile picture, and age (used solely to filter age-appropriate films).
        • Your viewing activity: Films watched, likes, ratings, and creators you follow so your feed stays personalized.
        • Creator submissions: Film titles, descriptions, and streaming links.

        3. HOW YOUR DATA IS STORED & PROTECTED
        • Your account is secured by Google Firebase Authentication with industry-standard encryption.
        • Your private viewing data is kept safe and is never sold to advertisers.

        4. PROTECTING TEENS & YOUNG VIEWERS
        • CineMora is strictly for users aged 13 and above.
        • "A" rated (Adult 18+) content is automatically hidden from users under 18 years old.

        5. EASY ACCOUNT & DATA DELETION
        • You have full control. Tap "Delete Account" in Profile Settings anytime to permanently erase your account, email, and personal profile from our servers.

        6. CONTACT & SUPPORT
        • For privacy questions or assistance, email us directly at: $CONTACT_EMAIL.
    """.trimIndent()

    val COMMUNITY_GUIDELINES = """
        CINEMORA COMMUNITY GUIDELINES
        Effective: $EFFECTIVE_DATE

        1. PURE CINEMA EXPERIENCE
        Cinemora is built for uninterrupted movie streaming. We pride ourselves on clean viewing with zero clickbait.

        2. RESPECTFUL DISCUSSIONS
        Support indie directors, actors, and fellow viewers. Constructive criticism is welcomed, but abusive, defamatory, or hateful comments are removed immediately.

        3. CREATOR TRANSPARENCY
        Filmmakers using generative AI tools are encouraged to disclose tools used in the Creator Studio to inspire the community.

        4. SAFE ENVIRONMENT
        Harmful, illegal, or graphic violence not fitting artistic cinema is strictly prohibited. Violations lead to immediate account suspension.
    """.trimIndent()

    val COPYRIGHT_POLICY = """
        CINEMORA COPYRIGHT & DMCA POLICY
        Effective: $EFFECTIVE_DATE

        1. RESPECT FOR ORIGINAL CREATORS
        Every filmmaker submitting to CineMora warrants that they hold the necessary rights, licenses, and permissions for their story, cast, and music.

        2. REPORTING COPYRIGHT INFRINGEMENT
        If you believe a film on CineMora infringes your copyrighted work:
        1. Tap the "Report" button on the movie details page and select "Copyright or Intellectual Property", OR
        2. Email us directly at $CONTACT_EMAIL with:
           • The title of your copyrighted work and proof of ownership or link.
           • The title of the film on CineMora.
           • Details of the specific scenes or audio infringed.

        3. SWIFT RESOLUTION
        Our admin team investigates all copyright notices immediately. Verified infringing material is restricted or removed within 24 to 48 hours.
    """.trimIndent()

    val CONTENT_RATING_POLICY = """
        CINEMORA CONTENT & AGE RATING GUIDELINES
        Effective: $EFFECTIVE_DATE

        CineMora applies independent platform age ratings to help audiences discover age-appropriate cinema:

        • U (Universal): Suitable for all age groups. Clean, family-friendly cinema.
        • U/A 7+: Suitable for ages 7 and above. May contain mild fantasy themes.
        • U/A 13+: Suitable for teens aged 13 and above. May contain mild action or drama.
        • U/A 16+: Suitable for viewers aged 16 and above. May contain intense suspense or stylized action.
        • A (Adults 18+): Restricted strictly to viewers aged 18 and older. May contain mature themes, psychological horror, or strong language.
          NOTE: "A" rated titles are hidden automatically from viewers under 18.

        These guidelines are independent platform self-ratings created by CineMora for viewer safety and discovery.
    """.trimIndent()
}

@Composable
fun LegalDocumentViewerDialog(
    title: String,
    content: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = CineSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, CineBorder),
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.85f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
            ) {
                Text(
                    text = title,
                    color = CinemaGold,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
                Text(
                    text = "CineMora Community & Creator Trust",
                    color = CineTextMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                HorizontalDivider(color = CineBorder)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = content,
                            color = CineTextPrimary,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }

                HorizontalDivider(color = CineBorder)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Questions? cinemora2027@gmail.com",
                        color = CinemaGold,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                    Button(
                        onClick = onDismiss,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CinemaGold,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
