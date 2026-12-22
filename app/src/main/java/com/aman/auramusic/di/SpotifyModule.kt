package com.aman.auramusic.di

import android.content.Context
import com.aman.auramusic.spotify.SpotifyApiClient
import com.aman.auramusic.spotify.SpotifyCanvasProvider
import com.aman.auramusic.spotify.SpotifyLibraryCache
import com.aman.auramusic.spotify.SpotifyTrackMapper
import com.aman.auramusic.spotify.UnsupportedSpotifyCanvasProvider
import com.aman.auramusic.spotify.auth.EncryptedSpotifyCredentialStore
import com.aman.auramusic.spotify.auth.SpotifyAuthorizationService
import com.aman.auramusic.spotify.auth.SpotifyCredentialPurpose
import com.aman.auramusic.spotify.auth.SpotifyCredentialStore
import com.aman.auramusic.spotify.auth.SpotifyOAuthApi
import com.aman.auramusic.spotify.auth.SpotifySession
import com.aman.auramusic.spotify.auth.SpotifyTokenSession
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import javax.inject.Named
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object SpotifyModule {

    @Provides
    @Singleton
    fun provideEncryptedSpotifyCredentialStore(
        @ApplicationContext context: Context
    ): EncryptedSpotifyCredentialStore = EncryptedSpotifyCredentialStore(context)

    @Provides
    @Singleton
    fun provideSpotifyCredentialStore(
        store: EncryptedSpotifyCredentialStore
    ): SpotifyCredentialStore = store

    @Provides
    @Singleton
    fun provideSpotifyAuthorizationService(
        okHttpClient: OkHttpClient
    ): SpotifyAuthorizationService = SpotifyOAuthApi(baseClient = okHttpClient)

    @Provides
    @Singleton
    @Named("spotifyCatalog")
    fun provideSpotifyCatalogSession(
        credentialStore: SpotifyCredentialStore,
        authorizationService: SpotifyAuthorizationService
    ): SpotifySession = SpotifyTokenSession(
        credentials = credentialStore,
        authorization = authorizationService,
        purpose = SpotifyCredentialPurpose.CATALOG
    )

    @Provides
    @Singleton
    @Named("spotifyPlayback")
    fun provideSpotifyPlaybackSession(
        credentialStore: SpotifyCredentialStore,
        authorizationService: SpotifyAuthorizationService
    ): SpotifySession = SpotifyTokenSession(
        credentials = credentialStore,
        authorization = authorizationService,
        purpose = SpotifyCredentialPurpose.PLAYBACK
    )

    @Provides
    @Singleton
    fun provideSpotifyApiClient(): SpotifyApiClient = SpotifyApiClient()

    @Provides
    @Singleton
    fun provideSpotifyLibraryCache(
        @ApplicationContext context: Context
    ): SpotifyLibraryCache = SpotifyLibraryCache(context)

    @Provides
    @Singleton
    fun provideSpotifyTrackMapper(): SpotifyTrackMapper = SpotifyTrackMapper()

    @Provides
    @Singleton
    fun provideSpotifyCanvasProvider(): SpotifyCanvasProvider = UnsupportedSpotifyCanvasProvider()
}
