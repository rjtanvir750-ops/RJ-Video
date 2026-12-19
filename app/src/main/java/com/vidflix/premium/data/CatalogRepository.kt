package com.vidflix.premium.data

import com.vidflix.premium.data.model.MediaItem

data class PlatformInfo(
    val name: String,
    val domain: String,
    val category: String,
    val status: String,
    val notes: String
)

object CatalogRepository {
    val categories = listOf(
        "All", "Trending", "Movies", "Music", "Shorts", "Live", "Education", "Gaming", "Sports", "News", "4K"
    )

    val mediaFeed: List<MediaItem> = listOf(
        MediaItem(
            id = "m1",
            title = "Big Buck Bunny (Open Movie)",
            creator = "Blender Foundation",
            category = "Movies",
            duration = "09:56",
            quality = "1080p",
            thumbnailUrl = "https://peach.blender.org/wp-content/uploads/title_anouncement.jpg?x11217",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/BigBuckBunny.mp4",
            description = "Classic Blender open-source animated short film in crisp HD.",
            viewCount = "14.2M"
        ),
        MediaItem(
            id = "m2",
            title = "Sintel — Fantasy Animated Film",
            creator = "Blender Studio",
            category = "Movies",
            duration = "14:48",
            quality = "4K",
            thumbnailUrl = "https://durian.blender.org/wp-content/uploads/2010/06/sintel_poster.jpg",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
            description = "Epic open movie about a girl searching for her dragon Scales.",
            viewCount = "9.8M"
        ),
        MediaItem(
            id = "m3",
            title = "Tears of Steel (Sci-Fi VFX)",
            creator = "Blender Institute",
            category = "Trending",
            duration = "12:14",
            quality = "4K",
            thumbnailUrl = "https://mango.blender.org/wp-content/uploads/2012/09/01_thom_celia_bridge.jpg",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/TearsOfSteel.mp4",
            description = "Open-source sci-fi short film blending live action and CGI.",
            viewCount = "7.4M"
        ),
        MediaItem(
            id = "m4",
            title = "Elephants Dream (Surreal Animation)",
            creator = "Orange Open Movie",
            category = "Education",
            duration = "10:53",
            quality = "1080p",
            thumbnailUrl = "https://orange.blender.org/wp-content/themes/orange/images/media/gallery/emo_still1.jpg",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ElephantsDream.mp4",
            description = "The world's first open movie produced using Blender.",
            viewCount = "4.1M"
        ),
        MediaItem(
            id = "m5",
            title = "Apple Bip-Bop Adaptive HLS Live Stream",
            creator = "HLS Test Stream",
            category = "Live",
            duration = "LIVE",
            quality = "Adaptive",
            thumbnailUrl = "https://images.unsplash.com/photo-1518770660439-4636190af475?w=640",
            streamUrl = "https://devstreaming-cdn.apple.com/videos/streaming/examples/img_bipbop_adv_example_fmp4/master.m3u8",
            description = "Multi-bitrate fMP4 HLS adaptive stream for testing quality switching & subtitles.",
            isLive = true,
            viewCount = "Live"
        ),
        MediaItem(
            id = "m6",
            title = "For Bigger Blazes — Quick Clip",
            creator = "RJFlix Shorts",
            category = "Shorts",
            duration = "00:15",
            quality = "1080p",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerBlazes.jpg",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
            description = "Fast 15-second visual showcase clip.",
            isShort = true,
            viewCount = "2.5M"
        ),
        MediaItem(
            id = "m7",
            title = "For Bigger Escape — Action Short",
            creator = "RJFlix Shorts",
            category = "Gaming",
            duration = "00:15",
            quality = "1080p",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerEscapes.jpg",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerEscapes.mp4",
            description = "High-energy action sequence.",
            isShort = true,
            viewCount = "1.9M"
        ),
        MediaItem(
            id = "m8",
            title = "For Bigger Joyrides — Motorsport",
            creator = "Speed Channel",
            category = "Sports",
            duration = "00:15",
            quality = "1080p",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/ForBiggerJoyreads.jpg",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/ForBiggerJoyrides.mp4",
            description = "High-speed automotive footage.",
            isShort = true,
            viewCount = "3.1M"
        ),
        MediaItem(
            id = "m9",
            title = "SoundHelix Electronic Ambient Track 1",
            creator = "SoundHelix Audio",
            category = "Music",
            duration = "06:12",
            quality = "320kbps MP3",
            thumbnailUrl = "https://images.unsplash.com/photo-1511671782779-c97d3d27a1d4?w=640",
            streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
            description = "Algorithmic ambient electronic music track for background & equalizer testing.",
            viewCount = "890K"
        ),
        MediaItem(
            id = "m10",
            title = "SoundHelix Synthwave Track 2",
            creator = "SoundHelix Audio",
            category = "Music",
            duration = "07:05",
            quality = "320kbps MP3",
            thumbnailUrl = "https://images.unsplash.com/photo-1470225620780-dba8ba36b745?w=640",
            streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
            description = "Deep bass synthwave track ideal for testing RJFlix Bass Boost & Equalizer.",
            viewCount = "640K"
        ),
        MediaItem(
            id = "m11",
            title = "Subaru Outback On Street And Dirt",
            creator = "Auto Review",
            category = "News",
            duration = "09:54",
            quality = "720p",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/SubaruOutbackOnStreetAndDirt.jpg",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/SubaruOutbackOnStreetAndDirt.mp4",
            description = "Road & off-road automotive feature.",
            viewCount = "1.1M"
        ),
        MediaItem(
            id = "m12",
            title = "We Are Going On Bullrun",
            creator = "Documentary Hub",
            category = "4K",
            duration = "00:47",
            quality = "4K",
            thumbnailUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/images/WeAreGoingOnBullrun.jpg",
            streamUrl = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/WeAreGoingOnBullrun.mp4",
            description = "High-clarity rally documentary clip.",
            viewCount = "2.2M"
        )
    )

    val supportedPlatforms: List<PlatformInfo> = listOf(
        PlatformInfo("YouTube & Shorts", "youtube.com", "Video", "Supported", "Open in built-in browser or paste link for playback/info"),
        PlatformInfo("SoundCloud", "soundcloud.com", "Audio", "Supported", "Stream & detect public audio tracks"),
        PlatformInfo("Bandcamp", "bandcamp.com", "Audio", "Supported", "Independent artist audio streams"),
        PlatformInfo("Vimeo", "vimeo.com", "Video", "Supported", "HD/4K creative video playback"),
        PlatformInfo("Dailymotion", "dailymotion.com", "Video", "Supported", "WebView + media sniffer integration"),
        PlatformInfo("Facebook Video", "facebook.com", "Social", "Supported", "Share-to-RJFlix & public video detection"),
        PlatformInfo("Instagram", "instagram.com", "Social", "Supported", "Built-in browser & share link support"),
        PlatformInfo("TikTok", "tiktok.com", "Short Video", "Supported", "Short video link recognition"),
        PlatformInfo("X (Twitter)", "x.com", "Social", "Supported", "Public media link detection"),
        PlatformInfo("Reddit", "reddit.com", "Community", "Supported", "Media & thread browser support"),
        PlatformInfo("Pinterest", "pinterest.com", "Images/Video", "Supported", "Image & clip detection"),
        PlatformInfo("Telegram Web", "t.me", "Messaging", "Supported", "Public channel media links"),
        PlatformInfo("Twitch", "twitch.tv", "Live", "Supported", "Live stream & VOD browsing"),
        PlatformInfo("Spotify Web", "open.spotify.com", "Music", "Recognized", "Link recognition & web player"),
        PlatformInfo("Direct MP4 / WebM", "Direct URL", "Stream", "Native", "Hardware-accelerated Media3 ExoPlayer + Download"),
        PlatformInfo("Direct MP3 / M4A", "Direct URL", "Audio", "Native", "Background audio + Equalizer + Download"),
        PlatformInfo("HLS (.m3u8) & DASH (.mpd)", "Adaptive", "Stream", "Native", "Adaptive bitrate streaming in RJFlix Player")
    )
}
