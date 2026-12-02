package org.cis120.electiongame;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.JFrame;

/**
 * Shared audio owner for Campaign Clash.
 *
 * v15.1 centralizes the soundtrack so Quick Play, Campaign Mode, Campaign
 * matches, CustomDialog, and button sound effects all use the same
 * SoundtrackPlayer instance. This prevents separate screens from creating
 * independent players and gives us one place to add volume controls or more
 * advanced audio settings later.
 */
public final class GameAudioManager {

    private static final Map<String, String> LEGACY_TRACK_TITLES = legacyTrackTitles();
    private static SoundtrackPlayer soundtrackPlayer;

    private GameAudioManager() {
        // Utility class.
    }

    /** Prepare the shared playlist while the title screen is still hidden. */
    static synchronized SoundtrackPlayer prepareDefaultSoundtrack(String prefix) {
        if (soundtrackPlayer == null) {
            soundtrackPlayer = new SoundtrackPlayer(buildDefaultTracks(prefix));
        }
        return soundtrackPlayer;
    }

    /** Start the soundtrack on first use by a standalone screen. */
    public static synchronized SoundtrackPlayer initializeDefaultSoundtrack(String prefix) {
        if (soundtrackPlayer == null) {
            prepareDefaultSoundtrack(prefix).play();
        }
        return soundtrackPlayer;
    }

    /**
     * General initializer retained for future alternate playlists/testing.
     */
    public static synchronized SoundtrackPlayer initialize(List<String> tracks) {
        if (soundtrackPlayer == null) {
            soundtrackPlayer = new SoundtrackPlayer(tracks);
            soundtrackPlayer.play();
        }
        return soundtrackPlayer;
    }

    public static synchronized SoundtrackPlayer getSoundtrackPlayer() {
        return soundtrackPlayer;
    }

    public static synchronized boolean isInitialized() {
        return soundtrackPlayer != null;
    }

    public static void playSoundEffect(String resourcePath) {
        SoundtrackPlayer player = getSoundtrackPlayer();
        if (player != null) {
            player.playSoundEffect(resourcePath);
        }
    }

    /**
     * Reusable audio dialog for both the main game and Campaign Mode.
     */
    public static void showAudioSettingsDialog(JFrame parent, String titleImagePath) {
        SoundtrackPlayer player = getSoundtrackPlayer();
        if (player == null) {
            CustomDialog.showCustomDialog(
                    parent,
                    "Audio controls are not available yet.",
                    titleImagePath,
                    new String[] { "Back" },
                    "settings",
                    0.65,
                    1.0
            );
            return;
        }

        int choice;
        do {
            String currentTrackMessage = player.isMuted()
                    ? "Audio is muted."
                    : "Current track: " + friendlyTrackName(player.getCurrentTrackName());
            String muteLabel = player.isMuted() ? "Unmute" : "Mute";

            choice = CustomDialog.showCustomDialog(
                    parent,
                    currentTrackMessage,
                    titleImagePath,
                    new String[] { "Previous Track", "Next Track", muteLabel, "Back" },
                    "settings"
            );

            if (choice == 0) {
                player.playPreviousTrack();
            } else if (choice == 1) {
                player.playNextTrack();
            } else if (choice == 2) {
                player.toggleMute();
            }
        } while (choice != 3 && choice != -1);
    }

    private static List<String> buildDefaultTracks(String prefix) {
        String safePrefix = prefix == null ? "" : prefix;
        List<String> tracks = new ArrayList<String>();
        for (String basename : LEGACY_TRACK_TITLES.keySet()) {
            tracks.add(safePrefix + "files/" + basename + ".MP3");
        }

        // Library of Congress National Jukebox. Each item ID identifies the exact recording.
        // Anna Chandler, 1916: jukebox-653071
        tracks.add(safePrefix + "files/She's Good Enough to Be Your Baby's Mother.MP3");
        // Victor Male Quartet, 1915: jukebox-12143
        tracks.add(safePrefix + "files/Hail to the Chief.MP3");
        // Arthur Fields, 1919: jukebox-31568
        tracks.add(safePrefix + "files/How Ya Gonna Keep 'Em Down on the Farm.MP3");
        // Prince's Band, 1912: jukebox-750572
        tracks.add(safePrefix + "files/Washington Post March.MP3");
        // Vess L. Ossman, 1906: jukebox-122422
        tracks.add(safePrefix + "files/The Buffalo Rag.MP3");
        // Europe's Society Orchestra, 1914: jukebox-134538
        tracks.add(safePrefix + "files/The Castles in Europe (Castle House Rag).MP3");
        // Victor Military Band, 1916: jukebox-17181
        tracks.add(safePrefix + "files/Missouri Waltz.MP3");

        // Arthur Pryor's Band, 1908: Library of Congress jukebox-126673
        tracks.add(safePrefix + "files/The Teddy Bears' Picnic.MP3");
        // Bessie Smith with Louis Armstrong, 1925: Columbia 14064-D (140241-1), Internet Archive JV-1426
        tracks.add(safePrefix + "files/St. Louis Blues.MP3");
        // United States Marine Band, 1906: Victor 4911, Bicentennial Collection disc 1, track 25
        tracks.add(safePrefix + "files/Maple Leaf Rag.MP3");
        // Harvey Hindermyer, 1908: Library of Congress jukebox-730655
        tracks.add(safePrefix + "files/Take Me Out to the Ball Game.MP3");
        // Georgia Melodians, 1924: Edison 51347-R, disc transfer by cdbpdx.com
        tracks.add(safePrefix + "files/Teapot Dome Blues.MP3");

        // Billy Murray, 1917, Edison 50443.
        tracks.add(safePrefix + "files/Over There.MP3");
        // Scott Joplin rag, performed by IE in 2007.
        tracks.add(safePrefix + "files/The Entertainer.MP3");
        return tracks;
    }

    // Original recordings have compact filenames. Use these titles in the music menu.
    private static Map<String, String> legacyTrackTitles() {
        Map<String, String> titles = new LinkedHashMap<>();
        titles.put("americathebeautiful", "America the Beautiful");
        titles.put("battlehymnoftherepublic", "Battle Hymn of the Republic");
        titles.put("columbiathegemoftheocean", "Columbia, the Gem of the Ocean");
        titles.put("dixie", "Dixie");
        titles.put("mycountrytisofthee", "My Country, 'Tis of Thee");
        titles.put("starsandstripesforever", "The Stars and Stripes Forever");
        titles.put("starspangledbanner", "The Star-Spangled Banner");
        titles.put("whenjohnnycomesmarchinghome", "When Johnny Comes Marching Home");
        titles.put("yankeedoodle", "Yankee Doodle");
        titles.put("youreagrandoldflag", "You're a Grand Old Flag");
        titles.put("camptownraces", "Camptown Races");
        titles.put("itsalonglongwaytotipperary", "It's a Long, Long Way to Tipperary");
        titles.put("justlikewashingtoncrossedthedelawaregeneralpershingwillcrosstherhine",
                "Just Like Washington Crossed the Delaware, General Pershing Will Cross the Rhine");
        titles.put("myoldkentuckyhome", "My Old Kentucky Home");
        titles.put("onthealamo", "On the Alamo");
        titles.put("onthemississippi", "On the Mississippi");
        titles.put("packupyourtroublesinyouroldkitbagandsmilesmilesmile",
                "Pack Up Your Troubles in Your Old Kit-Bag and Smile, Smile, Smile");
        titles.put("ragtimecowboyjoe", "Ragtime Cowboy Joe");
        titles.put("swanee", "Swanee");
        titles.put("temptationrag", "Temptation Rag");
        titles.put("thebattlecryoffreedom", "The Battle Cry of Freedom");
        titles.put("tramptramptramp", "Tramp! Tramp! Tramp!");
        return titles;
    }

    private static String friendlyTrackName(String trackPath) {
        if (trackPath == null || trackPath.trim().isEmpty()) {
            return "Unknown";
        }

        String clean = trackPath.replace('\\', '/');
        int slash = clean.lastIndexOf('/');
        if (slash >= 0 && slash + 1 < clean.length()) {
            clean = clean.substring(slash + 1);
        }

        int dot = clean.lastIndexOf('.');
        if (dot > 0) {
            clean = clean.substring(0, dot);
        }
        return LEGACY_TRACK_TITLES.getOrDefault(clean, clean);
    }
}
