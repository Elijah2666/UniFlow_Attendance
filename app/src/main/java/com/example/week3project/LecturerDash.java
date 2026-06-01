package com.example.week3project;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;
import android.os.Environment;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import java.util.ArrayList;
import java.util.List;

public class LecturerDash extends AppCompatActivity {

    Button btnReports, btnCourses, btnSecurity, btnLogout, btnOpen, btnView, btnClose;
    EditText txtName, txtEmail;
    Spinner spCourse;
    FirebaseAuth mAuth;
    
    List<String> assignedCourses = new ArrayList<>();
    String currentLecturerName = "";

    @SuppressLint("MissingInflatedId")
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_lecturer_dash);

        mAuth = FirebaseAuth.getInstance();

        // Bind views
        txtName = findViewById(R.id.txtName);
        txtEmail = findViewById(R.id.txtEmail);
        btnReports = findViewById(R.id.btnReports);
        btnCourses = findViewById(R.id.btnCourses);
        btnSecurity = findViewById(R.id.btnSecurity);
        btnLogout = findViewById(R.id.btnLogout);
        btnOpen = findViewById(R.id.btnOpen);
        btnView = findViewById(R.id.btnView);
        btnClose = findViewById(R.id.btnClose);
        spCourse = findViewById(R.id.spCourse);

        // Fill data from Intent if available
        if (getIntent().hasExtra("lecturerName")) {
            currentLecturerName = getIntent().getStringExtra("lecturerName");
            if (txtName != null && currentLecturerName != null) txtName.setText(currentLecturerName);
        }
        if (mAuth.getCurrentUser() != null && txtEmail != null) {
            txtEmail.setText(mAuth.getCurrentUser().getEmail());
        }

        // Fetch assigned courses
        fetchAssignedCourses();

        // Click listeners
        btnReports.setOnClickListener(v -> generateAttendancePDF());
        btnCourses.setOnClickListener(v -> Toast.makeText(this, "You have " + assignedCourses.size() + " courses assigned", Toast.LENGTH_SHORT).show());
        btnSecurity.setOnClickListener(v -> Toast.makeText(this, "Security alert triggered", Toast.LENGTH_SHORT).show());
        btnOpen.setOnClickListener(v -> openSession());
        btnView.setOnClickListener(v -> Toast.makeText(this, "Viewing attendance", Toast.LENGTH_SHORT).show());
        btnClose.setOnClickListener(v -> closeSession());

        btnLogout.setOnClickListener(v -> showLogoutDialog());

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        // Back button protection
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                showLogoutDialog();
            }
        });
    }

    private void generateAttendancePDF() {
        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("AttendanceRecords")
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        PdfDocument document = new PdfDocument();
                        PdfDocument.PageInfo pageInfo = new PdfDocument.PageInfo.Builder(300, 600, 1).create();
                        PdfDocument.Page page = document.startPage(pageInfo);
                        Canvas canvas = page.getCanvas();
                        Paint paint = new Paint();

                        paint.setTextSize(12);
                        paint.setColor(Color.BLACK);
                        canvas.drawText("University Attendance Report", 10, 25, paint);
                        canvas.drawText("Lecturer: " + currentLecturerName, 10, 45, paint);
                        
                        int y = 75;
                        paint.setTextSize(8);
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            String course = ds.child("course").getValue(String.class);
                            String status = ds.child("status").getValue(String.class);
                            String student = ds.child("studentId").getValue(String.class);
                            
                            if (assignedCourses.contains(course)) {
                                canvas.drawText(course + " | " + student + " | " + status, 10, y, paint);
                                y += 15;
                                if (y > 580) break; // Simple page break check
                            }
                        }

                        document.finishPage(page);

                        File file = new File(getExternalFilesDir(null), "AttendanceReport.pdf");
                        try {
                            document.writeTo(new FileOutputStream(file));
                            Toast.makeText(LecturerDash.this, "PDF Exported to: " + file.getAbsolutePath(), Toast.LENGTH_LONG).show();
                        } catch (IOException e) {
                            Toast.makeText(LecturerDash.this, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show();
                        }
                        document.close();
                    }

                    @Override
                    public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
                });
    }

    private void fetchAssignedCourses() {
        if (currentLecturerName == null || currentLecturerName.isEmpty()) return;

        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Courses")
                .orderByChild("lecturer").equalTo(currentLecturerName)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        assignedCourses.clear();
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            String name = ds.child("name").getValue(String.class);
                            assignedCourses.add(name);
                        }
                        btnCourses.setText("My Courses (" + assignedCourses.size() + ")");
                        
                        ArrayAdapter<String> adapter = new ArrayAdapter<>(LecturerDash.this, 
                                android.R.layout.simple_spinner_dropdown_item, assignedCourses);
                        spCourse.setAdapter(adapter);
                    }

                    @Override
                    public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
                });
    }

    private void openSession() {
        if (spCourse.getSelectedItem() == null) return;
        String courseName = spCourse.getSelectedItem().toString();

        // 1. Get Course details to find venue
        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Courses")
                .orderByChild("name").equalTo(courseName)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            String venue = ds.child("venue").getValue(String.class);
                            if (venue != null) {
                                // 2. Get Venue coordinates
                                fetchVenueAndOpen(courseName, venue);
                                return;
                            }
                        }
                    }
                    @Override
                    public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
                });
    }

    private void fetchVenueAndOpen(String course, String venueName) {
        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Locations").child(venueName)
                .addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(@androidx.annotation.NonNull DataSnapshot snapshot) {
                        if (snapshot.exists()) {
                            Double lat = snapshot.child("latitude").getValue(Double.class);
                            Double lng = snapshot.child("longitude").getValue(Double.class);
                            Double rad = snapshot.child("radius").getValue(Double.class);

                            // 3. Create Session
                            java.util.HashMap<String, Object> session = new java.util.HashMap<>();
                            session.put("course", course);
                            session.put("venue", venueName);
                            session.put("latitude", lat);
                            session.put("longitude", lng);
                            session.put("radius", rad);
                            session.put("status", "active");
                            session.put("startTime", System.currentTimeMillis());

                            FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                                    .getReference("Sessions").child(course).setValue(session);
                            
                            Toast.makeText(LecturerDash.this, "Session Opened for " + course, Toast.LENGTH_SHORT).show();
                        } else {
                            Toast.makeText(LecturerDash.this, "Venue location not set by Admin", Toast.LENGTH_LONG).show();
                        }
                    }
                    @Override
                    public void onCancelled(@androidx.annotation.NonNull DatabaseError error) {}
                });
    }

    private void closeSession() {
        if (spCourse.getSelectedItem() == null) return;
        String courseName = spCourse.getSelectedItem().toString();
        FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Sessions").child(courseName).child("status").setValue("inactive");
        Toast.makeText(this, "Session Closed", Toast.LENGTH_SHORT).show();
    }

    private void showLogoutDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Are you sure you want to logout?")
                .setPositiveButton("Logout", (dialog, which) -> {
                    mAuth.signOut();
                    Intent intent = new Intent(LecturerDash.this, MainActivity.class);
                    intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                    startActivity(intent);
                    finish();
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}