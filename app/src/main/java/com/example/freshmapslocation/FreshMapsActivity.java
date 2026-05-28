package com.example.freshmapslocation;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.MapView;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.MarkerOptions;

/*
 * APPLICATION NEUVE : FreshGoogleMapsLocation
 * -------------------------------------------
 * Ce fichier ne reprend pas l'ancien package ni l'ancienne Activity.
 *
 * Objectifs couverts :
 * 1. Afficher une Google Map.
 * 2. Demander la permission de localisation.
 * 3. Ecouter GPS_PROVIDER et NETWORK_PROVIDER.
 * 4. Ajouter un marker à chaque nouvelle position.
 * 5. Afficher une boîte de dialogue si le GPS est désactivé.
 * 6. Zoomer automatiquement vers la position reçue.
 */
public class FreshMapsActivity extends Activity implements OnMapReadyCallback {

    private static final int LOCATION_REQUEST_CODE = 200;
    private static final long UPDATE_TIME_MS = 1000L;
    private static final float UPDATE_DISTANCE_M = 0f;
    private static final float MAP_ZOOM = 15f;

    private MapView mapView;
    private GoogleMap map;
    private TextView tvState;
    private LocationManager locationManager;

    private int markerNumber = 0;
    private boolean alreadyAskedForGps = false;

    private final LocationListener positionListener = new LocationListener() {
        @Override
        public void onLocationChanged(Location location) {
            // Chaque nouvelle position passe par une seule méthode centrale.
            paintPositionOnMap(location);
        }

        @Override
        public void onProviderEnabled(String provider) {
            write("Provider activé : " + provider);
        }

        @Override
        public void onProviderDisabled(String provider) {
            write("Provider désactivé : " + provider);
            buildAlertMessageNoGps();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_maps);

        tvState = findViewById(R.id.tvState);
        mapView = findViewById(R.id.mapView);
        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        /*
         * MapView possède son propre cycle de vie.
         * onCreate(savedInstanceState) prépare la carte avant getMapAsync().
         */
        mapView.onCreate(savedInstanceState);
        mapView.getMapAsync(this);
    }

    @Override
    public void onMapReady(GoogleMap googleMap) {
        map = googleMap;
        Toast.makeText(this, "Map Ready", Toast.LENGTH_SHORT).show();

        /*
         * Marker initial, comme dans le template Google Maps Activity.
         * Il prouve que l'objet GoogleMap est disponible.
         */
        LatLng sydney = new LatLng(-34, 151);
        map.addMarker(new MarkerOptions().position(sydney).title("Marker in Sydney"));
        map.moveCamera(CameraUpdateFactory.newLatLng(sydney));

        if (hasLocationPermission()) {
            startLocationListening();
        } else {
            requestPermissions(
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_REQUEST_CODE
            );
        }
    }

    private void startLocationListening() {
        if (!hasLocationPermission()) {
            return;
        }

        /*
         * Le point bleu Google Maps est pratique pendant les tests.
         * Il nécessite la même permission que requestLocationUpdates().
         */
        try {
            map.setMyLocationEnabled(true);
        } catch (SecurityException exception) {
            write("Impossible d'activer le point bleu.");
        }

        if (!isGpsEnabled()) {
            buildAlertMessageNoGps();
        }

        subscribe(LocationManager.NETWORK_PROVIDER);
        subscribe(LocationManager.GPS_PROVIDER);

        /*
         * Bonus utile : si Android connaît déjà une ancienne position,
         * on l'affiche immédiatement au lieu d'attendre un nouveau signal.
         */
        Location cachedLocation = bestCachedLocation();
        if (cachedLocation != null) {
            paintPositionOnMap(cachedLocation);
        } else {
            write("En attente d'une position GPS ou réseau...");
        }
    }

    private void subscribe(String provider) {
        if (!locationManager.isProviderEnabled(provider)) {
            write(provider + " désactivé.");
            return;
        }

        try {
            locationManager.requestLocationUpdates(
                    provider,
                    UPDATE_TIME_MS,
                    UPDATE_DISTANCE_M,
                    positionListener
            );
            write("Ecoute active : " + provider);
        } catch (SecurityException exception) {
            write("Permission manquante pour : " + provider);
        } catch (IllegalArgumentException exception) {
            write("Provider introuvable : " + provider);
        }
    }

    private void paintPositionOnMap(Location location) {
        if (map == null) {
            return;
        }

        markerNumber++;

        double latitude = location.getLatitude();
        double longitude = location.getLongitude();
        LatLng point = new LatLng(latitude, longitude);

        map.addMarker(
                new MarkerOptions()
                        .position(point)
                        .title("Position " + markerNumber)
        );

        map.animateCamera(CameraUpdateFactory.newLatLngZoom(point, MAP_ZOOM));

        String message =
                "Nouvelle position #" + markerNumber +
                        "\nLatitude : " + latitude +
                        "\nLongitude : " + longitude +
                        "\nProvider : " + location.getProvider();

        write(message);
        Toast.makeText(this, latitude + " " + longitude, Toast.LENGTH_SHORT).show();
    }

    private Location bestCachedLocation() {
        if (!hasLocationPermission()) {
            return null;
        }

        try {
            Location gps = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
            Location network = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);

            if (gps == null) {
                return network;
            }
            if (network == null) {
                return gps;
            }

            return gps.getAccuracy() <= network.getAccuracy() ? gps : network;
        } catch (SecurityException exception) {
            return null;
        }
    }

    private boolean hasLocationPermission() {
        boolean fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        boolean coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
        return fine || coarse;
    }

    private boolean isGpsEnabled() {
        try {
            return locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER);
        } catch (Exception exception) {
            return false;
        }
    }

    private void buildAlertMessageNoGps() {
        /*
         * Petite protection : si GPS et Network appellent tous les deux onProviderDisabled,
         * on évite d'empiler deux dialogues identiques.
         */
        if (alreadyAskedForGps) {
            return;
        }
        alreadyAskedForGps = true;

        final AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setMessage(getString(R.string.gps_message))
                .setCancelable(false)
                .setPositiveButton(getString(R.string.gps_yes), new DialogInterface.OnClickListener() {
                    public void onClick(final DialogInterface dialog, final int id) {
                        startActivity(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS));
                    }
                })
                .setNegativeButton(getString(R.string.gps_no), new DialogInterface.OnClickListener() {
                    public void onClick(final DialogInterface dialog, final int id) {
                        dialog.cancel();
                    }
                });
        final AlertDialog alert = builder.create();
        alert.show();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);

        if (requestCode == LOCATION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Permission accordée", Toast.LENGTH_SHORT).show();
                startLocationListening();
            } else {
                Toast.makeText(this, "Permission refusée", Toast.LENGTH_LONG).show();
                write("Permission refusée. La carte reste affichée, mais sans localisation.");
            }
        }
    }

    private void write(String text) {
        tvState.setText(text);
    }

    @Override
    protected void onStart() {
        super.onStart();
        mapView.onStart();
    }

    @Override
    protected void onResume() {
        super.onResume();
        alreadyAskedForGps = false;
        mapView.onResume();
    }

    @Override
    protected void onPause() {
        mapView.onPause();
        super.onPause();
    }

    @Override
    protected void onStop() {
        mapView.onStop();
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        locationManager.removeUpdates(positionListener);
        mapView.onDestroy();
        super.onDestroy();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        mapView.onLowMemory();
    }
}
