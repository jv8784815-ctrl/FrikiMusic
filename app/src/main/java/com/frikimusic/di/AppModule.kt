/*
 * FrikiMusic (2026)
 * © Josexo — github.com/jv8784815-ctrl
 * GPL-3.0 License | Contributors: see git history
 * Keep this notice intact (GPL-3.0, sections 4 and 5).
 * SPDX-License-Identifier: GPL-3.0-only
 */

package com.frikimusic.di

import com.frikimusic.data.remote.InnerTubeApi
import com.frikimusic.data.remote.InnerTubeStreamExtractor
import com.frikimusic.data.remote.LyricsApi
import com.frikimusic.data.remote.YouTubeMusicClient
import com.frikimusic.data.remote.YouTubeStreamExtractor
import com.frikimusic.data.remote.lyrics.*
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideInnerTubeApi(client: YouTubeMusicClient): InnerTubeApi = client.api

    @Provides
    @Singleton
    fun provideYouTubeMusicClient(): YouTubeMusicClient = YouTubeMusicClient()

    @Provides
    @Singleton
    fun provideYouTubeStreamExtractor(): YouTubeStreamExtractor = YouTubeStreamExtractor()

    @Provides
    @Singleton
    fun provideInnerTubeStreamExtractor(): InnerTubeStreamExtractor = InnerTubeStreamExtractor()

    @Provides
    @Singleton
    fun provideLyricsApi(): LyricsApi = Retrofit.Builder()
        .baseUrl(LyricsApi.BASE_URL)
        .addConverterFactory(GsonConverterFactory.create())
        .build()
        .create(LyricsApi::class.java)

    @Provides
    @Singleton
    fun provideLrcLibProvider(): LrcLibProvider = LrcLibProvider()

    @Provides
    @Singleton
    fun provideSimpMusicProvider(): SimpMusicProvider = SimpMusicProvider()

    @Provides
    @Singleton
    fun provideUnisonProvider(): UnisonProvider = UnisonProvider()

    @Provides
    @Singleton
    fun provideKuGouProvider(): KuGouProvider = KuGouProvider()

    @Provides
    @Singleton
    fun provideBetterLyricsProvider(): BetterLyricsProvider = BetterLyricsProvider()

    @Provides
    @Singleton
    fun providePaxsenixMusixmatchProvider(): PaxsenixMusixmatchProvider = PaxsenixMusixmatchProvider()

    @Provides
    @Singleton
    fun providePaxsenixAppleMusicProvider(): PaxsenixAppleMusicProvider = PaxsenixAppleMusicProvider()

    @Provides
    @Singleton
    fun providePaxsenixSpotifyProvider(): PaxsenixSpotifyProvider = PaxsenixSpotifyProvider()

    @Provides
    @Singleton
    fun providePaxsenixNeteaseProvider(): PaxsenixNeteaseProvider = PaxsenixNeteaseProvider()

    @Provides
    @Singleton
    fun providePaxsenixYouTubeProvider(): PaxsenixYouTubeProvider = PaxsenixYouTubeProvider()

    @Provides
    @Singleton
    fun providePaxsenixProvider(): PaxsenixProvider = PaxsenixProvider()

    @Provides
    @Singleton
    fun provideYouLyPlusProvider(): YouLyPlusProvider = YouLyPlusProvider()

}
