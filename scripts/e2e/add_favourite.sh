#!/bin/sh
# End-to-end check: adding a city from search confirms it, returns to Favourites and lists it
# straight away and after a restart; adding a saved city again says so and changes nothing.
#
# Usage: scripts/e2e/add_favourite.sh [emulator-serial]   (after ./gradlew :app:assembleDebug)
#
# 1. Backs up the app's database (debug build, via run-as) and restores it at the end, so the
#    emulator's own favourites are left as they were.
# 2. Opens the Favourites tab, taps "Add place", searches for Nairobi and taps the first result:
#    the app must go back to Favourites by itself, say "Added Nairobi to your favourites" and list
#    Nairobi with a forecast, without a restart. Adds Lagos the same way.
# 3. Adds Nairobi again: the app must say it's already a favourite, go back, and keep one Nairobi
#    card, still above Lagos.
# 4. Restarts the app (it opens on Home) and opens Favourites: both must still be there, in order.
# 5. Writes screenshots and a report to build/e2e/add-favourite-<timestamp>/.
#
# Ways adding a favourite could fail, which the steps above check: nothing confirms the add (no
# message), or a message shows but the place isn't saved; the search screen stays open, inviting a
# second tap; the message is lost when the screen closes; adding a saved place again replaces it,
# so it moves to the end (and a renamed place gets its old name back), or it's listed twice; the
# "already saved" case claims a new add; the place is gone after a restart; a crash (logcat).
# Not checked here: the "Couldn't add" message, which needs the database to fail.
set -eu

SERIAL="${1:-emulator-5554}"
. "$(dirname "$0")/lib.sh"
OUT="$ROOT/build/e2e/add-favourite-$(date +%Y%m%d-%H%M%S)"

CITY=Nairobi
HOME_TITLE='text="Your Current Location"'
FAVOURITES_TITLE='text="Favourite Locations"'
ADD_BUTTON='content-desc="Add place"'
SEARCH_RESULTS='text="Search Results"'
# On the Favourites tab the card title is just the place name.
CITY_CARD="text=\"$CITY\""

SECOND_CITY=Lagos
# Searches for $1 from the Favourites tab and taps the first result ($2 names the screenshot).
add_city() {
    tap_node "$ADD_BUTTON" || fail "Couldn't tap 'Add place'"
    sleep 2
    adb shell input text "$1"
    wait_for "text=\"$1[^\"]*, [A-Z][A-Z]\"" 30 || { shot "$2"; fail "No search result for $1 ($2.png)"; }
    shot "$2"
    tap_node "text=\"$1[^\"]*, [A-Z][A-Z]\""
}
# The top edge, in pixels, of the first node whose text is exactly $1.
top_of() { ui | grep -oE "text=\"$1\"[^>]*bounds=\"\[[0-9]+,[0-9]+" | head -1 | sed 's/.*,//'; }
# One $CITY card, above $SECOND_CITY: adding $CITY again mustn't duplicate it or move it.
check_order() {
    cards=$(ui | grep -oE "$CITY_CARD" | wc -l | tr -d ' ')
    [ "$cards" = 1 ] || { shot "$1"; fail "$cards $CITY cards on Favourites, not 1 ($1.png)"; }
    first=$(top_of $CITY) second=$(top_of $SECOND_CITY)
    [ -n "$first" ] && [ -n "$second" ] && [ "$first" -lt "$second" ] \
        || { shot "$1"; fail "$CITY isn't above $SECOND_CITY any more: re-adding it moved it ($1.png)"; }
    pass "one $CITY card, still above $SECOND_CITY ($1.png)"
}

restore_database() {
    adb shell am force-stop $PKG
    adb shell run-as $PKG sh -c "'rm -rf databases && cp -r files/e2e-databases-backup databases && rm -rf files/e2e-databases-backup'" \
        || echo "WARNING: couldn't restore the database backup in files/e2e-databases-backup"
}

start_report "Add favourite E2E"

step "Install and back up the database"
wake_device
network_on
wait_for_network
adb install -r "$APK" >/dev/null
adb shell pm grant $PKG android.permission.ACCESS_FINE_LOCATION
adb shell pm grant $PKG android.permission.ACCESS_COARSE_LOCATION
adb shell am force-stop $PKG
adb shell run-as $PKG sh -c "'rm -rf files/e2e-databases-backup && mkdir -p files databases && cp -r databases files/e2e-databases-backup'"
trap restore_database EXIT
# Start without Nairobi, whatever the backup holds.
adb shell run-as $PKG sh -c "'rm -rf databases'"
pass "database backed up to files/e2e-databases-backup; starting with no favourites"

step "Search for $CITY and add it"
adb logcat -c
start_vane -S
wait_for "$HOME_TITLE" || { shot 1-home; fail "Home screen never opened (1-home.png)"; }
open_tab Favourites || { shot 1-favourites; fail "Couldn't open the Favourites tab (1-favourites.png)"; }
wait_for "$ADD_BUTTON" || { shot 1-favourites; fail "No 'Add place' button on the Favourites tab (1-favourites.png)"; }
shot 1-favourites
add_city $CITY 2-search
wait_for "text=\"Added $CITY to your favourites\"" 10 || { shot 3-added; fail "No message confirmed adding $CITY (3-added.png)"; }
shot 3-added
pass "tapping $CITY said \"Added $CITY to your favourites\" (3-added.png)"
ui | grep -qE "$FAVOURITES_TITLE" || { shot 3-added; fail "The app stayed on the search screen after adding $CITY (3-added.png)"; }
pass "the app went back to the Favourites tab by itself"

step "Favourites tab lists $CITY without a restart"
wait_for "$CITY_CARD" 30 || { shot 3-favourites-after-add; fail "$CITY isn't on the Favourites tab after adding it (3-favourites-after-add.png)"; }
shot 3-favourites-after-add
pass "$CITY shows on the Favourites tab straight after adding it (3-favourites-after-add.png)"

step "Add $SECOND_CITY, then $CITY again"
add_city $SECOND_CITY 4-search-second
wait_for "text=\"Added $SECOND_CITY to your favourites\"" 10 || { shot 4-second; fail "No message confirmed adding $SECOND_CITY (4-second.png)"; }
wait_for "text=\"$SECOND_CITY\"" 30 || { shot 4-second; fail "$SECOND_CITY isn't on the Favourites tab (4-second.png)"; }
add_city $CITY 5-search-again
wait_for "text=\"$CITY is already in your favourites\"" 10 || { shot 5-again; fail "Adding $CITY again didn't say it's already a favourite (5-again.png)"; }
shot 5-again
ui | grep -qE "text=\"Added $CITY" && fail "Adding $CITY again claimed a new add (5-again.png)"
wait_for "$FAVOURITES_TITLE" 10 || { shot 5-again; fail "Adding $CITY again didn't go back to Favourites (5-again.png)"; }
pass "adding $CITY again said it's already in your favourites and went back (5-again.png)"
check_order 5-again

step "Restart: $CITY and $SECOND_CITY are still there"
start_vane -S
wait_for "$HOME_TITLE" || { shot 6-restarted; fail "Home screen never opened after the restart (6-restarted.png)"; }
open_tab Favourites || { shot 6-restarted; fail "Couldn't open the Favourites tab after the restart (6-restarted.png)"; }
wait_for "$CITY_CARD" 30 || { shot 6-restarted; fail "$CITY is gone after a restart (6-restarted.png)"; }
wait_for "text=\"$SECOND_CITY\"" 30 || { shot 6-restarted; fail "$SECOND_CITY is gone after a restart (6-restarted.png)"; }
shot 6-restarted
check_order 6-restarted
pass "$CITY and $SECOND_CITY are still favourites after restarting the app (6-restarted.png)"
check_no_crash

adb shell svc power stayon false >/dev/null 2>&1 || true
echo "Done. Artifacts in $OUT"
cat "$OUT/report.md"
