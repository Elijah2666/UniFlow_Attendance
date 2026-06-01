package com.example.week3project;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import androidx.biometric.BiometricPrompt;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import java.util.concurrent.Executor;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class StudentDash extends AppCompatActivity {

    // Views
    Spinner spinnerCourses;
    TextView txtVenue, txtLecturer;
    LinearLayout btnMarkAttendance, btnLogout, btnEnrollCourse;
    LinearLayout navHome, navReport, navDevice, navLogout;
    
    // New dynamic views
    LinearLayout sessionCardContent, enrolledCoursesList, recentAttendanceList;
    TextView tvNoActiveSession, tvNoEnrolledCourses;
    TextView tvSessionCourse, tvSessionCode, tvSessionVenue, tvSessionTimer, tvAttendanceStatusHint;
    TextView icSessionVerified, icLocationVerified;

    // Firebase
    FirebaseAuth mAuth;
    DatabaseReference reference;

    // Course data
    List<String> courseList = new ArrayList<>();
    List<String> venueList = new ArrayList<>();
    List<String> lecturerList = new ArrayList<>();
    
    LocationManager locationManager;
    String enrolledCourse = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_student_dash);

        // Firebase
        mAuth     = FirebaseAuth.getInstance();
        reference = FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/").getReference("Users");

        // Check if user is logged in
        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser == null) {
            Toast.makeText(this,
                    "Please log in first",
                    Toast.LENGTH_SHORT).show();
            startActivity(new Intent(this, MainActivity.class));
            finish();
            return;
        }

        // Bind views
        spinnerCourses    = findViewById(R.id.spinnerCourses);
        txtVenue          = findViewById(R.id.txtVenue);
        txtLecturer       = findViewById(R.id.txtLecturer);
        btnMarkAttendance = findViewById(R.id.btnMarkAttendance);
        btnLogout         = findViewById(R.id.btnLogout);
        btnEnrollCourse   = findViewById(R.id.btnEnrollCourse);
        navHome           = findViewById(R.id.navHome);
        navReport         = findViewById(R.id.navReport);
        navDevice         = findViewById(R.id.navDevice);
        navLogout         = findViewById(R.id.navLogout);
        
        sessionCardContent = findViewById(R.id.sessionCardContent);
        enrolledCoursesList = findViewById(R.id.enrolledCoursesList);
        recentAttendanceList = findViewById(R.id.recentAttendanceList);
        tvNoActiveSession = findViewById(R.id.tvNoActiveSession);
        tvNoEnrolledCourses = findViewById(R.id.tvNoEnrolledCourses);
        
        tvSessionCourse = findViewById(R.id.tvSessionCourse);
        tvSessionCode = findViewById(R.id.tvSessionCode);
        tvSessionVenue = findViewById(R.id.tvSessionVenue);
        tvSessionTimer = findViewById(R.id.tvSessionTimer);
        tvAttendanceStatusHint = findViewById(R.id.tvAttendanceStatusHint);
        icSessionVerified = findViewById(R.id.icSessionVerified);
        icLocationVerified = findViewById(R.id.icLocationVerified);

        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);

        // Load student data from Firebase
        loadStudentData(currentUser.getUid());
        
        // Load courses from Firebase
        loadCoursesFromFirebase();

        spinnerCourses.setOnItemSelectedListener(
                new android.widget.AdapterView.OnItemSelectedListener() {
                    @Override
                    public void onItemSelected(
                            android.widget.AdapterView<?> parent,
                            View view, int position, long id) {
                        if (position < venueList.size()) {
                            txtVenue.setText(venueList.get(position));
                            txtLecturer.setText(lecturerList.get(position));
                        }
                    }
                    @Override
                    public void onNothingSelected(
                            android.widget.AdapterView<?> parent) {}
                });

        // Mark attendance (Manual check if already detected or force re-check)
        btnMarkAttendance.setOnClickListener(v -> {
            if (enrolledCourse != null && !enrolledCourse.isEmpty()) {
                checkActiveSessionAndMarkAttendance(enrolledCourse);
            } else {
                Toast.makeText(this, "Please enroll in a course first", Toast.LENGTH_SHORT).show();
            }
        });

        // Enroll course
        btnEnrollCourse.setOnClickListener(v -> {
            String course = spinnerCourses.getSelectedItem().toString();
            Toast.makeText(this,
                    "Enrolled in " + course,
                    Toast.LENGTH_SHORT).show();
            saveEnrollmentToFirebase(course);
        });

        // Logout button in card
        btnLogout.setOnClickListener(v -> showLogoutDialog());

        // Bottom nav
        navLogout.setOnClickListener(v -> showLogoutDialog());
        navHome.setOnClickListener(v ->
                Toast.makeText(this, "You are on Home",
                        Toast.LENGTH_SHORT).show());
        navReport.setOnClickListener(v ->
                Toast.makeText(this, "Report coming soon",
                        Toast.LENGTH_SHORT).show());
        navDevice.setOnClickListener(v ->
                Toast.makeText(this, "My Device coming soon",
                        Toast.LENGTH_SHORT).show());

        // Back button
        getOnBackPressedDispatcher().addCallback(this,
                new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        showLogoutDialog();
                    }
                });
    }

    // ─────────────────────────────────────────
    // LOAD COURSES FROM FIREBASE
    // ─────────────────────────────────────────
    private void checkActiveSessionAndMarkAttendance(String course) {
        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Sessions").child(course)
                .addValueEventListener(new com.google.firebase.database.ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            String status = snapshot.child("status").getValue(String.class);
                            if ("active".equals(status)) {
                                sessionCardContent.setVisibility(View.VISIBLE);
                                tvNoActiveSession.setVisibility(View.GONE);
                                
                                tvSessionCourse.setText(course);
                                tvSessionCode.setText(snapshot.child("code").getValue(String.class));
                                tvSessionVenue.setText(snapshot.child("venue").getValue(String.class));
                                icSessionVerified.setText("✓");
                                icSessionVerified.setBackgroundResource(android.R.color.holo_green_light);
                                
                                Double sessionLat = snapshot.child("latitude").getValue(Double.class);
                                Double sessionLng = snapshot.child("longitude").getValue(Double.class);
                                Double radius = snapshot.child("radius").getValue(Double.class);

                                if (sessionLat != null && sessionLng != null && radius != null) {
                                    detectAttendance(course, sessionLat, sessionLng, radius);
                                }
                            } else {
                                sessionCardContent.setVisibility(View.GONE);
                                tvNoActiveSession.setVisibility(View.VISIBLE);
                            }
                        } else {
                            sessionCardContent.setVisibility(View.GONE);
                            tvNoActiveSession.setVisibility(View.VISIBLE);
                        }
                    }

                    @Override
                    public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {}
                });
    }

    private void detectAttendance(String course, double sLat, double sLng, double radius) {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.ACCESS_FINE_LOCATION}, 101);
            return;
        }

        Location studentLoc = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (studentLoc == null) {
            studentLoc = locationManager.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
        }

        if (studentLoc != null) {
            // Feature 1: Anti-Spoofing (Mock Location Detection)
            if (studentLoc.isFromMockProvider()) {
                Toast.makeText(this, "⚠️ Mock location detected! Action flagged.", Toast.LENGTH_LONG).show();
                flagSecurityAlert("Mock Location Detected", "Student tried to spoof GPS location.");
                return;
            }

            float[] results = new float[1];
            Location.distanceBetween(studentLoc.getLatitude(), studentLoc.getLongitude(), sLat, sLng, results);
            float distanceInMeters = results[0];

            boolean isPresent = distanceInMeters <= radius;
            if (isPresent) {
                // Feature 4: Biometric Authentication before saving
                showBiometricPrompt(course, distanceInMeters);
            } else {
                icLocationVerified.setText("✗");
                icLocationVerified.setBackgroundResource(android.R.color.holo_red_light);
                tvAttendanceStatusHint.setText("Out of range: " + (int)distanceInMeters + "m away");
                saveAttendanceRecord(course, false, distanceInMeters);
            }
        } else {
            tvAttendanceStatusHint.setText("Detecting location...");
            locationManager.requestSingleUpdate(LocationManager.GPS_PROVIDER, location -> {
                float[] results = new float[1];
                Location.distanceBetween(location.getLatitude(), location.getLongitude(), sLat, sLng, results);
                boolean inRange = results[0] <= radius;
                if (inRange) {
                    icLocationVerified.setText("✓");
                    icLocationVerified.setBackgroundResource(android.R.color.holo_green_light);
                }
                saveAttendanceRecord(course, inRange, results[0]);
            }, null);
        }
    }

    private void showBiometricPrompt(String course, float distance) {
        Executor executor = ContextCompat.getMainExecutor(this);
        BiometricPrompt biometricPrompt = new BiometricPrompt(this, executor, new BiometricPrompt.AuthenticationCallback() {
            @Override
            public void onAuthenticationError(int errorCode, @androidx.annotation.NonNull CharSequence errString) {
                super.onAuthenticationError(errorCode, errString);
                Toast.makeText(StudentDash.this, "Authentication error: " + errString, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onAuthenticationSucceeded(@androidx.annotation.NonNull BiometricPrompt.AuthenticationResult result) {
                super.onAuthenticationSucceeded(result);
                icLocationVerified.setText("✓");
                icLocationVerified.setBackgroundResource(android.R.color.holo_green_light);
                tvAttendanceStatusHint.setText("Verified & Present!");
                saveAttendanceRecord(course, true, distance);
            }

            @Override
            public void onAuthenticationFailed() {
                super.onAuthenticationFailed();
                Toast.makeText(StudentDash.this, "Authentication failed", Toast.LENGTH_SHORT).show();
            }
        });

        BiometricPrompt.PromptInfo promptInfo = new BiometricPrompt.PromptInfo.Builder()
                .setTitle("Verify Identity")
                .setSubtitle("Confirm your identity to mark attendance")
                .setNegativeButtonText("Cancel")
                .build();

        biometricPrompt.authenticate(promptInfo);
    }

    private void flagSecurityAlert(String type, String message) {
        String userId = mAuth.getCurrentUser().getUid();
        java.util.HashMap<String, Object> alert = new java.util.HashMap<>();
        alert.put("userId", userId);
        alert.put("type", type);
        alert.put("message", message);
        alert.put("timestamp", System.currentTimeMillis());

        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("SecurityFlags").push().setValue(alert);
    }

    private void saveAttendanceRecord(String course, boolean isPresent, float distance) {
        if (mAuth.getCurrentUser() == null) return;
        String userId = mAuth.getCurrentUser().getUid();
        java.util.HashMap<String, Object> record = new java.util.HashMap<>();
        record.put("course", course);
        record.put("studentId", userId);
        record.put("status", isPresent ? "Present" : "Absent");
        record.put("distance", distance);
        record.put("timestamp", System.currentTimeMillis());

        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("AttendanceRecords")
                .push()
                .setValue(record);
    }
    
    private void loadRecentAttendance() {
        String userId = mAuth.getCurrentUser().getUid();
        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("AttendanceRecords")
                .orderByChild("studentId").equalTo(userId)
                .limitToLast(5)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        recentAttendanceList.removeAllViews();
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            addAttendanceRow(ds);
                        }
                    }
                    @Override public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
                });
    }

    private void addAttendanceRow(DataSnapshot ds) {
        String course = ds.child("course").getValue(String.class);
        String status = ds.child("status").getValue(String.class);
        Long timestamp = ds.child("timestamp").getValue(Long.class);
        
        View row = getLayoutInflater().inflate(R.layout.item_attendance_row, recentAttendanceList, false);
        TextView tvCourse = row.findViewById(R.id.tvRecentCourse);
        TextView tvTime = row.findViewById(R.id.tvRecentTime);
        TextView tvStatus = row.findViewById(R.id.tvRecentStatus);
        View indicator = row.findViewById(R.id.statusIndicator);
        
        tvCourse.setText(course);
        if (timestamp != null) {
            java.text.SimpleDateFormat sdf = new java.text.SimpleDateFormat("MMM dd, HH:mm", java.util.Locale.getDefault());
            tvTime.setText(sdf.format(new java.util.Date(timestamp)));
        }
        tvStatus.setText(status);
        
        if ("Present".equals(status)) {
            tvStatus.setTextColor(getResources().getColor(android.R.color.holo_green_dark));
            indicator.setBackgroundColor(getResources().getColor(android.R.color.holo_green_light));
        } else {
            tvStatus.setTextColor(getResources().getColor(android.R.color.holo_red_dark));
            indicator.setBackgroundColor(getResources().getColor(android.R.color.holo_red_light));
        }
        
        recentAttendanceList.addView(row, 0); // Add to top
    }

    private void loadEnrolledCourseUI(String courseName) {
        if (courseName == null || courseName.isEmpty()) {
            enrolledCoursesList.setVisibility(View.GONE);
            tvNoEnrolledCourses.setVisibility(View.VISIBLE);
            return;
        }
        
        // Feature 3: Subscribe to notifications for this course
        com.google.firebase.messaging.FirebaseMessaging.getInstance().subscribeToTopic(courseName.replace(" ", "_"));
        
        enrolledCoursesList.setVisibility(View.VISIBLE);
        tvNoEnrolledCourses.setVisibility(View.GONE);
        enrolledCoursesList.removeAllViews();

        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Courses")
                .orderByChild("name").equalTo(courseName)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            addEnrolledCourseRow(ds);
                        }
                    }
                    @Override public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
                });
    }

    private void addEnrolledCourseRow(DataSnapshot ds) {
        String name = ds.child("name").getValue(String.class);
        String code = ds.child("code").getValue(String.class);
        String venue = ds.child("venue").getValue(String.class);
        String lecturer = ds.child("lecturer").getValue(String.class);

        View row = getLayoutInflater().inflate(R.layout.item_enrolled_course, enrolledCoursesList, false);
        ((TextView)row.findViewById(R.id.tvCourseName)).setText(name);
        ((TextView)row.findViewById(R.id.tvCourseCode)).setText(code);
        ((TextView)row.findViewById(R.id.tvCourseVenue)).setText(venue);
        ((TextView)row.findViewById(R.id.tvCourseLecturer)).setText(lecturer);
        
        enrolledCoursesList.addView(row);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @androidx.annotation.NonNull String[] permissions, @androidx.annotation.NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 101 && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            if (!enrolledCourse.isEmpty()) {
                checkActiveSessionAndMarkAttendance(enrolledCourse);
            }
        }
    }

    private void loadCoursesFromFirebase() {
        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Courses")
                .addValueEventListener(new com.google.firebase.database.ValueEventListener() {
            @Override
            public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                courseList.clear();
                venueList.clear();
                lecturerList.clear();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    String name = ds.child("name").getValue(String.class);
                    String venue = ds.child("venue").getValue(String.class);
                    String lecturer = ds.child("lecturer").getValue(String.class);
                    
                    courseList.add(name);
                    venueList.add(venue);
                    lecturerList.add(lecturer);
                }
                ArrayAdapter<String> adapter = new ArrayAdapter<>(
                        StudentDash.this,
                        android.R.layout.simple_spinner_dropdown_item,
                        courseList);
                spinnerCourses.setAdapter(adapter);
            }

            @Override
            public void onCancelled(@androidx.annotation.NonNull com.google.firebase.database.DatabaseError error) {}
        });
    }

    // ─────────────────────────────────────────
    // LOAD STUDENT DATA FROM FIREBASE
    // ─────────────────────────────────────────
    private void loadStudentData(String userId) {
        String userEmail = mAuth.getCurrentUser() != null ? mAuth.getCurrentUser().getEmail() : null;

        // Use addValueEventListener for real-time UI updates
        reference.child(userId).addValueEventListener(new ValueEventListener() {
            @Override
            public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                if (snapshot.exists()) {
                    updateUI(snapshot);
                } else if (userEmail != null) {
                    searchByEmailAndFill(userEmail);
                }
            }

            @Override
            public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
        });
    }

    private void searchByEmailAndFill(String email) {
        // Try formatted email key in userDetails
        String formattedEmail = email.replace(".", "_").replace("@", "_at_");
        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("userDetails").child(formattedEmail).get().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult().exists()) {
                updateUI(task.getResult());
                return;
            }

            // Try email query in Users
            reference.orderByChild("email").equalTo(email).get().addOnCompleteListener(task2 -> {
                if (task2.isSuccessful() && task2.getResult().exists()) {
                    for (DataSnapshot ds : task2.getResult().getChildren()) {
                        updateUI(ds);
                        return;
                    }
                }
            });
        });
    }

    private void updateUI(DataSnapshot snapshot) {
        // Handle both "name" and "firstName/lastName"
        String rawName = snapshot.child("name").getValue(String.class);
        String finalName;
        if (rawName == null) {
            String fName = snapshot.child("firstName").getValue(String.class);
            String lName = snapshot.child("lastName").getValue(String.class);
            finalName = ((fName != null ? fName : "") + " " + (lName != null ? lName : "")).trim();
        } else {
            finalName = rawName;
        }

        String email = snapshot.child("email").getValue(String.class);
        String studentId = snapshot.child("studentId").getValue(String.class);
        enrolledCourse = snapshot.child("enrolledCourse").getValue(String.class);
        if (studentId == null) studentId = "N/A";

        // Check for active session if enrolled
        if (enrolledCourse != null && !enrolledCourse.isEmpty()) {
            checkActiveSessionAndMarkAttendance(enrolledCourse);
            loadEnrolledCourseUI(enrolledCourse);
        } else {
            sessionCardContent.setVisibility(View.GONE);
            tvNoActiveSession.setVisibility(View.VISIBLE);
            loadEnrolledCourseUI(null);
        }
        
        loadRecentAttendance();

        // Update top bar name
        TextView tvTopName = findViewById(R.id.tvTopStudentName);
        if (tvTopName != null && !finalName.isEmpty())
            tvTopName.setText(finalName);

        // Update profile card
        TextView tvProfileName = findViewById(R.id.tvProfileName);
        if (tvProfileName != null && !finalName.isEmpty())
            tvProfileName.setText(finalName);

        TextView tvProfileEmail = findViewById(R.id.tvProfileEmail);
        if (tvProfileEmail != null && email != null)
            tvProfileEmail.setText(email);

        TextView tvProfileId = findViewById(R.id.tvProfileId);
        if (tvProfileId != null)
            tvProfileId.setText(studentId);
    }

    // ─────────────────────────────────────────
    // SAVE ENROLLMENT TO FIREBASE
    // ─────────────────────────────────────────
    private void saveEnrollmentToFirebase(String course) {
        String userId = mAuth.getCurrentUser().getUid();
        reference.child(userId)
                .child("enrolledCourse")
                .setValue(course);
    }

    // ─────────────────────────────────────────
    // LOGOUT DIALOG
    // ─────────────────────────────────────────
    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Log Out")
                .setMessage("Are you sure you want to log out?")
                .setPositiveButton("Log Out", (dialog, which) -> {
                    mAuth.signOut();
                    Toast.makeText(this,
                            "Logged out successfully",
                            Toast.LENGTH_SHORT).show();
                    Intent intent = new Intent(
                            StudentDash.this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Stay", null)
                .show();
    }
}