package com.example.week3project;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.firebase.auth.FirebaseAuth;

import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.DatabaseReference;
import java.util.HashMap;

public class AdminDash extends AppCompatActivity {

    // Stats counters
    int totalCourses = 24;
    int totalStudents = 1284;
    int totalLecturers = 38;
    int totalAdmins = 5;

    // Stat TextViews
    TextView tvTotalCourses, tvTotalStudents, tvTotalLecturers, tvTotalAdmins;

    // Profile TextViews
    TextView tvAdminName, tvAdminEmail, tvAdminAvatar;

    // Buttons
    LinearLayout btnAddCourse, btnAddLecturer, btnAddGps, btnAddAdmin, btnLogout, btnViewAttendance;

    // GPS
    LocationManager locationManager;
    double detectedLat = 0.0;
    double detectedLng = 0.0;
    boolean locationDetected = false;
    static final int LOCATION_PERMISSION_REQUEST = 100;

    // Logged in admin details
    String loggedInName  = "John Doe";
    String loggedInEmail = "johndoe@uni.edu";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_admin_dash);

        // ---- Get passed login details from login screen ----
        if (getIntent().hasExtra("adminName")) {
            loggedInName  = getIntent().getStringExtra("adminName");
            loggedInEmail = getIntent().getStringExtra("adminEmail");
        }

        // ---- Bind profile TextViews ----
        tvAdminName   = findViewById(R.id.tvAdminName);
        tvAdminEmail  = findViewById(R.id.tvAdminEmail);
        tvAdminAvatar = findViewById(R.id.tvAdminAvatar);

        // ---- Set logged in admin details ----
        tvAdminName.setText(loggedInName);
        tvAdminEmail.setText("✉ " + loggedInEmail);

        // Auto-generate initials from name
        String[] nameParts = loggedInName.trim().split(" ");
        String initials = "";
        if (nameParts.length >= 2) {
            initials = String.valueOf(nameParts[0].charAt(0))
                    + String.valueOf(nameParts[1].charAt(0));
        } else if (nameParts.length == 1) {
            initials = String.valueOf(nameParts[0].charAt(0));
        }
        tvAdminAvatar.setText(initials.toUpperCase());

        // ---- Bind stat TextViews ----
        tvTotalCourses   = findViewById(R.id.tvTotalCourses);
        tvTotalStudents  = findViewById(R.id.tvTotalStudents);
        tvTotalLecturers = findViewById(R.id.tvTotalLecturers);
        tvTotalAdmins    = findViewById(R.id.tvTotalAdmins);

        // ---- Bind buttons ----
        btnAddCourse   = findViewById(R.id.btnAddCourse);
        btnAddLecturer = findViewById(R.id.btnAddLecturer);
        btnAddGps      = findViewById(R.id.btnAddGps);
        btnAddAdmin    = findViewById(R.id.btnAddAdmin);
        btnLogout      = findViewById(R.id.btnLogout);
        btnViewAttendance = findViewById(R.id.btnViewAttendance);

        // ---- Set click listeners ----
        btnAddCourse.setOnClickListener(v -> showAddCourseDialog());
        btnViewAttendance.setOnClickListener(v -> {
            Toast.makeText(this, "Attendance Records coming soon", Toast.LENGTH_SHORT).show();
        });
        btnAddLecturer.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDash.this, Register.class);
            intent.putExtra("preselectRole", "lecturer");
            startActivity(intent);
        });
        btnAddGps.setOnClickListener(v -> checkLocationPermissionAndShowDialog());
        btnAddAdmin.setOnClickListener(v -> {
            Intent intent = new Intent(AdminDash.this, Register.class);
            intent.putExtra("preselectRole", "admin");
            startActivity(intent);
        });
        btnLogout.setOnClickListener(v -> showLogoutConfirmDialog());

        // ---- Initialize LocationManager ----
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        // ---- Back button protection (modern approach) ----
        getOnBackPressedDispatcher().addCallback(this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        new AlertDialog.Builder(AdminDash.this)
                                .setTitle("Exit Dashboard")
                                .setMessage("Do you want to log out and exit?")
                                .setPositiveButton("Log Out", (dialog, which) -> {
                                    FirebaseAuth.getInstance().signOut();
                                    Intent intent = new Intent(
                                            AdminDash.this, MainActivity.class);
                                    intent.setFlags(
                                            Intent.FLAG_ACTIVITY_NEW_TASK
                                                    | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                                    startActivity(intent);
                                    finish();
                                })
                                .setNegativeButton("Stay", null)
                                .show();
                    }
                });
    }

    // ─────────────────────────────────────────
// GPS PERMISSION CHECK
// ─────────────────────────────────────────
    private void checkLocationPermissionAndShowDialog() {
        if (ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    },
                    LOCATION_PERMISSION_REQUEST);
        } else {
            // Start fetching location first then open dialog
            fetchLocationThenOpenDialog();
        }
    }

    // ─────────────────────────────────────────
// FETCH LOCATION FIRST THEN OPEN DIALOG
// ─────────────────────────────────────────
    private void fetchLocationThenOpenDialog() {
        if (ActivityCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        // Show loading toast while fetching
        Toast.makeText(this,
                "📍 Detecting location...",
                Toast.LENGTH_SHORT).show();

        // Try GPS provider first
        Location lastKnown = locationManager
                .getLastKnownLocation(LocationManager.GPS_PROVIDER);

        // Try network provider if GPS has no cache
        if (lastKnown == null) {
            lastKnown = locationManager
                    .getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        }

        // Try passive provider as last resort
        if (lastKnown == null) {
            lastKnown = locationManager
                    .getLastKnownLocation(LocationManager.PASSIVE_PROVIDER);
        }

        if (lastKnown != null) {
            // Found cached location — open dialog immediately
            detectedLat = lastKnown.getLatitude();
            detectedLng = lastKnown.getLongitude();
            locationDetected = true;
            showAddGpsDialog();
        } else {
            // No cache — request fresh location update
            Toast.makeText(this,
                    "⏳ Getting fresh location, please wait...",
                    Toast.LENGTH_SHORT).show();

            LocationListener tempListener = new LocationListener() {
                @Override
                public void onLocationChanged(@NonNull Location location) {
                    detectedLat = location.getLatitude();
                    detectedLng = location.getLongitude();
                    locationDetected = true;
                    locationManager.removeUpdates(this);
                    // Now open dialog with location ready
                    showAddGpsDialog();
                }

                @Override
                public void onProviderDisabled(@NonNull String provider) {
                    Toast.makeText(AdminDash.this,
                            "Please enable GPS in settings",
                            Toast.LENGTH_LONG).show();
                }
            };

            // Request from both providers
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                        LocationManager.GPS_PROVIDER,
                        0, 0, tempListener);
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                        LocationManager.NETWORK_PROVIDER,
                        0, 0, tempListener);
            }

            // If neither provider is enabled
            if (!locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                    && !locationManager.isProviderEnabled(
                    LocationManager.NETWORK_PROVIDER)) {
                Toast.makeText(this,
                        "❌ GPS is disabled. Please enable it in Settings",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    // ─────────────────────────────────────────
// ADD GPS DIALOG — FIELDS ALREADY FILLED
// ─────────────────────────────────────────
    private void showAddGpsDialog() {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_add_gps, null);

        EditText etLocationName   = dialogView.findViewById(R.id.etLocationName);
        EditText etLatitude       = dialogView.findViewById(R.id.etLatitude);
        EditText etLongitude      = dialogView.findViewById(R.id.etLongitude);
        EditText etRadius         = dialogView.findViewById(R.id.etRadius);
        TextView tvLocationStatus = dialogView.findViewById(R.id.tvLocationStatus);

        // ✅ Fill fields immediately since location is already detected
        if (locationDetected) {
            etLatitude.setText(String.format("%.6f", detectedLat));
            etLongitude.setText(String.format("%.6f", detectedLng));
            tvLocationStatus.setText("✅ Location detected: "
                    + String.format("%.4f", detectedLat)
                    + ", "
                    + String.format("%.4f", detectedLng));
            tvLocationStatus.setTextColor(
                    getResources().getColor(android.R.color.holo_green_dark));
        } else {
            tvLocationStatus.setText("❌ Could not detect location");
            tvLocationStatus.setTextColor(
                    getResources().getColor(android.R.color.holo_red_dark));
        }

        new AlertDialog.Builder(this)
                .setTitle("Add GPS Location")
                .setView(dialogView)
                .setPositiveButton("Save", (dialog, which) -> {
                    String locName = etLocationName.getText().toString().trim();
                    String radius  = etRadius.getText().toString().trim();

                    if (locName.isEmpty()) {
                        Toast.makeText(this,
                                "Location name is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (radius.isEmpty()) {
                        Toast.makeText(this,
                                "Radius is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!locationDetected) {
                        Toast.makeText(this,
                                "Location not detected. Please enable GPS",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    try {
                        double rad = Double.parseDouble(radius);
                        if (rad <= 0) {
                            Toast.makeText(this,
                                    "Radius must be greater than 0",
                                    Toast.LENGTH_SHORT).show();
                            return;
                        }
                    } catch (NumberFormatException e) {
                        Toast.makeText(this,
                                "Enter a valid radius number",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    Toast.makeText(this,
                            "✓ Location \"" + locName + "\" saved!\n"
                                    + "Lat: " + String.format("%.6f", detectedLat)
                                    + "\nLng: " + String.format("%.6f", detectedLng),
                            Toast.LENGTH_LONG).show();

                    // Save to Firebase
                    DatabaseReference locRef = FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                            .getReference("Locations");
                    
                    HashMap<String, Object> locData = new HashMap<>();
                    locData.put("name", locName);
                    locData.put("latitude", detectedLat);
                    locData.put("longitude", detectedLng);
                    locData.put("radius", Double.parseDouble(radius));

                    locRef.child(locName).setValue(locData);
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ─────────────────────────────────────────
    // HANDLE PERMISSION RESULT
    // ─────────────────────────────────────────
    @Override
    public void onRequestPermissionsResult(int requestCode,
                                           @NonNull String[] permissions,
                                           @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == LOCATION_PERMISSION_REQUEST) {
            if (grantResults.length > 0
                    && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                fetchLocationThenOpenDialog();
            } else {
                Toast.makeText(this,
                        "Location permission is required to detect GPS",
                        Toast.LENGTH_SHORT).show();
            }
        }
    }


    // ─────────────────────────────────────────
    // ADD COURSE DIALOG
    // ─────────────────────────────────────────
    private void showAddCourseDialog() {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_add_course, null);

        EditText etCourseName     = dialogView.findViewById(R.id.etCourseName);
        EditText etCourseCode     = dialogView.findViewById(R.id.etCourseCode);
        EditText etCourseVenue    = dialogView.findViewById(R.id.etCourseVenue);
        EditText etCourseLecturer = dialogView.findViewById(R.id.etCourseLecturer);

        new AlertDialog.Builder(this)
                .setTitle("Add New Course")
                .setView(dialogView)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name     = etCourseName.getText().toString().trim();
                    String code     = etCourseCode.getText().toString().trim();
                    String venue    = etCourseVenue.getText().toString().trim();
                    String lecturer = etCourseLecturer.getText().toString().trim();

                    if (name.isEmpty()) {
                        Toast.makeText(this, "Course name is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (code.isEmpty()) {
                        Toast.makeText(this, "Course code is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (venue.isEmpty()) {
                        Toast.makeText(this, "Venue is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (lecturer.isEmpty()) {
                        Toast.makeText(this, "Lecturer name is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    // Save to Firebase
                    DatabaseReference coursesRef = FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                            .getReference("Courses");
                    String courseId = coursesRef.push().getKey();
                    
                    HashMap<String, Object> courseData = new HashMap<>();
                    courseData.put("id", courseId);
                    courseData.put("name", name);
                    courseData.put("code", code);
                    courseData.put("venue", venue);
                    courseData.put("lecturer", lecturer);
                    courseData.put("status", "active");

                    if (courseId != null) {
                        coursesRef.child(courseId).setValue(courseData).addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                totalCourses++;
                                tvTotalCourses.setText(String.valueOf(totalCourses));
                                Toast.makeText(this, "✓ Course \"" + name + "\" added to Database", Toast.LENGTH_SHORT).show();
                            } else {
                                Toast.makeText(this, "Failed to add course: " + task.getException().getMessage(), Toast.LENGTH_SHORT).show();
                            }
                        });
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ─────────────────────────────────────────
    // ADD LECTURER DIALOG
    // ─────────────────────────────────────────
    private void showAddLecturerDialog() {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_add_lecturer, null);

        EditText etLecturerName    = dialogView.findViewById(R.id.etLecturerName);
        EditText etLecturerEmail   = dialogView.findViewById(R.id.etLecturerEmail);
        EditText etLecturerStaffId = dialogView.findViewById(R.id.etLecturerStaffId);
        EditText etLecturerDept    = dialogView.findViewById(R.id.etLecturerDept);

        new AlertDialog.Builder(this)
                .setTitle("Add New Lecturer")
                .setView(dialogView)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name    = etLecturerName.getText().toString().trim();
                    String email   = etLecturerEmail.getText().toString().trim();
                    String staffId = etLecturerStaffId.getText().toString().trim();
                    String dept    = etLecturerDept.getText().toString().trim();

                    if (name.isEmpty()) {
                        Toast.makeText(this, "Full name is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (email.isEmpty()) {
                        Toast.makeText(this, "Email is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!android.util.Patterns.EMAIL_ADDRESS
                            .matcher(email).matches()) {
                        Toast.makeText(this, "Enter a valid email address",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (staffId.isEmpty()) {
                        Toast.makeText(this, "Staff ID is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (dept.isEmpty()) {
                        Toast.makeText(this, "Department is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    totalLecturers++;
                    tvTotalLecturers.setText(String.valueOf(totalLecturers));
                    Toast.makeText(this,
                            "✓ Lecturer \"" + name + "\" added!",
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ─────────────────────────────────────────
    // ADD ADMIN DIALOG
    // ─────────────────────────────────────────
    private void showAddAdminDialog() {
        View dialogView = LayoutInflater.from(this)
                .inflate(R.layout.dialog_add_admin, null);

        EditText etAdminName     = dialogView.findViewById(R.id.etAdminName);
        EditText etAdminEmail    = dialogView.findViewById(R.id.etAdminEmail);
        EditText etAdminPassword = dialogView.findViewById(R.id.etAdminPassword);
        EditText etAdminDept     = dialogView.findViewById(R.id.etAdminDept);

        new AlertDialog.Builder(this)
                .setTitle("Add New Admin")
                .setView(dialogView)
                .setPositiveButton("Add", (dialog, which) -> {
                    String name     = etAdminName.getText().toString().trim();
                    String email    = etAdminEmail.getText().toString().trim();
                    String password = etAdminPassword.getText().toString().trim();
                    String dept     = etAdminDept.getText().toString().trim();

                    if (name.isEmpty()) {
                        Toast.makeText(this, "Full name is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (email.isEmpty()) {
                        Toast.makeText(this, "Email is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (!android.util.Patterns.EMAIL_ADDRESS
                            .matcher(email).matches()) {
                        Toast.makeText(this, "Enter a valid email address",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (password.isEmpty()) {
                        Toast.makeText(this, "Password is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (password.length() < 6) {
                        Toast.makeText(this,
                                "Password must be at least 6 characters",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    if (dept.isEmpty()) {
                        Toast.makeText(this, "Department is required",
                                Toast.LENGTH_SHORT).show();
                        return;
                    }

                    totalAdmins++;
                    tvTotalAdmins.setText(String.valueOf(totalAdmins));
                    Toast.makeText(this,
                            "✓ Admin \"" + name + "\" added!",
                            Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    // ─────────────────────────────────────────
    // LOGOUT DIALOG
    // ─────────────────────────────────────────
    private void showLogoutConfirmDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log Out", (dialog, which) -> {
                    FirebaseAuth.getInstance().signOut();
                    Toast.makeText(this,
                            "Logged out successfully",
                            Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(AdminDash.this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}