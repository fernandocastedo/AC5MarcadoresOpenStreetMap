package com.example.testopenstreetmap;

import android.Manifest;
import android.app.AlertDialog;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.app.ActivityCompat;
import androidx.fragment.app.Fragment;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay;

public class MapFragment extends Fragment {

    private MapView mapView;
    private SharedPreferences prefs;
    private static final String PREF_KEY_MARKERS = "saved_markers_json";

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // Cargar configuración osmdroid (user agent, cache path, etc.)
        Context ctx = requireActivity().getApplicationContext();
        Configuration.getInstance().load(ctx, PreferenceManager.getDefaultSharedPreferences(ctx));

        prefs = PreferenceManager.getDefaultSharedPreferences(ctx);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View root = inflater.inflate(R.layout.fragment_map, container, false);
        mapView = root.findViewById(R.id.mapview);
        mapView.setTileSource(TileSourceFactory.MAPNIK);
        mapView.setMultiTouchControls(true);
        mapView.getController().setZoom(15.0);
        mapView.getController().setCenter(new GeoPoint(-16.5, -68.15)); // ejemplo: La Paz

        // Cargar marcadores guardados y añadirlos al mapa
        loadSavedMarkers();

        // Listener: clic en mapa -> abrir formulario para crear marcador
        mapView.setOnTouchListener((v, event) -> false); // no interferir con controles
        mapView.getOverlayManager().add(new org.osmdroid.views.overlay.MapEventsOverlay(
                new org.osmdroid.events.MapEventsReceiver() {
                    @Override
                    public boolean singleTapConfirmedHelper(GeoPoint p) {
                        // Abrir diálogo formulario para guardar marker en la coordenada p
                        showMarkerFormDialog(p);
                        return true; // consumido
                    }

                    @Override
                    public boolean longPressHelper(GeoPoint p) {
                        // opcional: manejar long press
                        return false;
                    }
                }
        ));

        return root;
    }

    // Muestra el formulario (AlertDialog con layout dialog_marker_form.xml)
    private void showMarkerFormDialog(final GeoPoint point) {
        LayoutInflater li = LayoutInflater.from(requireContext());
        View dialogView = li.inflate(R.layout.dialog_marker_form, null);
        final EditText etTitle = dialogView.findViewById(R.id.et_marker_title);
        final EditText etDesc = dialogView.findViewById(R.id.et_marker_description);

        AlertDialog.Builder builder = new AlertDialog.Builder(requireContext());
        builder.setTitle("Guardar marcador");
        builder.setView(dialogView);
        builder.setPositiveButton("Guardar", (dialog, which) -> {
            String title = etTitle.getText().toString().trim();
            String desc = etDesc.getText().toString().trim();

            if (title.isEmpty()) {
                Toast.makeText(requireContext(), "Ingrese un título", Toast.LENGTH_SHORT).show();
                return;
            }

            // Crear y añadir marker al mapa
            Marker marker = createMarker(point, title, desc);
            mapView.getOverlays().add(marker);
            mapView.invalidate();

            // Persistir marker en prefs (JSON)
            persistMarker(point.getLatitude(), point.getLongitude(), title, desc);

            Toast.makeText(requireContext(), "Marcador guardado", Toast.LENGTH_SHORT).show();
        });
        builder.setNegativeButton("Cancelar", (dialog, which) -> dialog.dismiss());
        builder.show();
    }

    // Crea un Marker con comportamiento al click que muestra la info guardada
    private Marker createMarker(GeoPoint point, String title, String description) {
        Marker marker = new Marker(mapView);
        marker.setPosition(point);
        marker.setTitle(title);
        marker.setSnippet(description);
        marker.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);

        // Al click del marker mostramos un diálogo con título y descripción
        marker.setOnMarkerClickListener((m, mapView1) -> {
            showMarkerInfoDialog(m.getTitle(), m.getSnippet());
            return true; // consumimos el evento
        });

        return marker;
    }

    // Muestra diálogo con la información del marker
    private void showMarkerInfoDialog(String title, String description) {
        AlertDialog.Builder b = new AlertDialog.Builder(requireContext());
        b.setTitle(title);
        if (description == null || description.isEmpty()) {
            b.setMessage("Sin descripción");
        } else {
            b.setMessage(description);
        }
        b.setPositiveButton("OK", (d, w) -> d.dismiss());
        b.show();
    }

    // Persistir marker (append) en SharedPreferences como JSONArray de objetos
    private void persistMarker(double lat, double lon, String title, String description) {
        try {
            String json = prefs.getString(PREF_KEY_MARKERS, null);
            JSONArray arr = (json == null) ? new JSONArray() : new JSONArray(json);

            JSONObject obj = new JSONObject();
            obj.put("lat", lat);
            obj.put("lon", lon);
            obj.put("title", title);
            obj.put("description", description);

            arr.put(obj);
            prefs.edit().putString(PREF_KEY_MARKERS, arr.toString()).apply();
        } catch (JSONException e) {
            e.printStackTrace();
            Toast.makeText(requireContext(), "Error guardando marcador", Toast.LENGTH_SHORT).show();
        }
    }

    // Carga marcadores guardados desde SharedPreferences y los muestra
    private void loadSavedMarkers() {
        String json = prefs.getString(PREF_KEY_MARKERS, null);
        if (json == null) return;

        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject obj = arr.getJSONObject(i);
                double lat = obj.optDouble("lat", Double.NaN);
                double lon = obj.optDouble("lon", Double.NaN);
                String title = obj.optString("title", "");
                String description = obj.optString("description", "");

                if (!Double.isNaN(lat) && !Double.isNaN(lon)) {
                    Marker m = createMarker(new GeoPoint(lat, lon), title, description);
                    mapView.getOverlays().add(m);
                }
            }
            mapView.invalidate();
        } catch (JSONException e) {
            e.printStackTrace();
        }
    }

    // ---------------- lifecycle forwarded to MapView ----------------
    @Override
    public void onResume() {
        super.onResume();
        if (mapView != null) mapView.onResume();
    }

    @Override
    public void onPause() {
        if (mapView != null) mapView.onPause();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        if (mapView != null) {
            mapView.onDetach();
            mapView = null;
        }
        super.onDestroyView();
    }
}
