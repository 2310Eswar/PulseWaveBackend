package com.musicapp.client;

import java.util.List;

public interface MusicSourceClient {
    String getSourceName();
    List<ExternalTrackMetadata> getTrending(int limit);
    List<ExternalTrackMetadata> search(String query, int limit);
}
