package com.example.testopenstreetmap;

import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.maps.CameraUpdateFactory;
import com.google.android.gms.maps.GoogleMap;
import com.google.android.gms.maps.OnMapReadyCallback;
import com.google.android.gms.maps.SupportMapFragment;
import com.google.android.gms.maps.model.BitmapDescriptorFactory;
import com.google.android.gms.maps.model.LatLng;
import com.google.android.gms.maps.model.Marker;
import com.google.android.gms.maps.model.MarkerOptions;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.Locale;

public class MapActivity extends AppCompatActivity implements OnMapReadyCallback, GoogleMap.OnMapClickListener, GoogleMap.OnMarkerClickListener {

    private GoogleMap mMap;
    private TextView tvLat, tvLon;
    private EditText etTitle, etDescription;
    private Button btnSave;

    private Marker tempMarker;

    private SharedPreferences prefs;
    private static final String PREF_KEY_MARKERS = "markers_json";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_map);

        tvLat = findViewById(R.id.tv_lat);
        tvLon = findViewById(R.id.tv_lon);
        etTitle = findViewById(R.id.et_title);
        etDescription = findViewById(R.id.et_description);
        btnSave = findViewById(R.id.btn_save);

        prefs = PreferenceManager.getDefaultSharedPreferences(this);

        SupportMapFragment mapFragment = (SupportMapFragment) getSupportFragmentManager()
                .findFragmentById(R.id.map_fragment);
        if (mapFragment != null) {
            mapFragment.getMapAsync(this);
        }

        btnSave.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {

                if (tempMarker == null) {
                    Toast.makeText(MapActivity.this, "Marca una ubicación primero", Toast.LENGTH_SHORT).show();
                    return;
                }

                String title = etTitle.getText().toString().trim();
                String desc = etDescription.getText().toString().trim();

                if (title.isEmpty()) {
                    Toast.makeText(MapActivity.this, "Ingrese un título", Toast.LENGTH_SHORT).show();
                    return;
                }

                tempMarker.setTitle(title);
                tempMarker.setSnippet(desc);
                tempMarker.setTag("saved");
                LatLng pos = tempMarker.getPosition();
                saveMarker(pos.latitude, pos.longitude, title, desc);

                etTitle.setText("");
                etDescription.setText("");
                tvLat.setText("--");
                tvLon.setText("--");

                tempMarker = null;
                Toast.makeText(MapActivity.this, "Marcador guardado", Toast.LENGTH_SHORT).show();
            }
        });
    }

    @Override
    public void onMapReady(@NonNull GoogleMap googleMap) {
        mMap = googleMap;

        LatLng initial = new LatLng(-16.5, -68.15);
        mMap.moveCamera(CameraUpdateFactory.newLatLngZoom(initial, 12f));

        mMap.setOnMapClickListener(this);
        mMap.setOnMarkerClickListener(this);

        loadSavedMarkers();
    }

    @Override
    public void onMapClick(@NonNull LatLng latLng) {
        if (tempMarker != null) tempMarker.remove();

        MarkerOptions mo = new MarkerOptions()
                .position(latLng)
                .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE));

        tempMarker = mMap.addMarker(mo);
        if (tempMarker != null) tempMarker.setTag("temp");

        tvLat.setText(String.format(Locale.US, "%.6f", latLng.latitude));
        tvLon.setText(String.format(Locale.US, "%.6f", latLng.longitude));

        etTitle.setText("");
        etDescription.setText("");
    }

    @Override
    public boolean onMarkerClick(@NonNull Marker marker) {
        Object tag = marker.getTag();
        if (tag != null && "temp".equals(tag)) {
            return true; // only temporary
        }

        String title = marker.getTitle() != null ? marker.getTitle() : "Sin título";
        String desc = marker.getSnippet() != null ? marker.getSnippet() : "Sin descripción";

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(desc)
                .setPositiveButton("OK", null)
                .setNegativeButton("Eliminar", (dialog, which) -> removeMarker(marker))
                .show();

        return true;
    }

    private void saveMarker(double lat, double lon, String title, String desc) {
        try {
            String json = prefs.getString(PREF_KEY_MARKERS, null);
            JSONArray arr = json != null ? new JSONArray(json) : new JSONArray();

            JSONObject obj = new JSONObject();
            obj.put("lat", lat);
            obj.put("lon", lon);
            obj.put("title", title);
            obj.put("desc", desc);

            arr.put(obj);
            prefs.edit().putString(PREF_KEY_MARKERS, arr.toString()).apply();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private void loadSavedMarkers() {
        String json = prefs.getString(PREF_KEY_MARKERS, null);
        if (json == null) return;

        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                double lat = obj.getDouble("lat");
                double lon = obj.getDouble("lon");
                String title = obj.getString("title");
                String desc = obj.getString("desc");

                MarkerOptions mo = new MarkerOptions()
                        .position(new LatLng(lat, lon))
                        .title(title)
                        .snippet(desc);

                Marker m = mMap.addMarker(mo);
                if (m != null) m.setTag("saved");
            }
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    private void removeMarker(Marker marker) {
        marker.remove();
        String json = prefs.getString(PREF_KEY_MARKERS, null);
        if (json == null) return;

        try {
            JSONArray arr = new JSONArray(json);
            JSONArray newArr = new JSONArray();
            LatLng pos = marker.getPosition();

            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                double lat = obj.getDouble("lat");
                double lon = obj.getDouble("lon");

                if (Math.abs(lat - pos.latitude) > 1e-6 || Math.abs(lon - pos.longitude) > 1e-6) {
                    newArr.put(obj);
                }
            }
            prefs.edit().putString(PREF_KEY_MARKERS, newArr.toString()).apply();
            Toast.makeText(this, "Marcador eliminado", Toast.LENGTH_SHORT).show();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }
}