package com.example.week3project;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.provider.Settings;
import android.util.Log;
import android.widget.CheckBox;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;

public class MainActivity extends AppCompatActivity {

    TextInputEditText etEmail, etPassword;
    MaterialButton btnLogin, btnSSO;
    TextView tvRegisterLink, tvForgotPassword;
    CheckBox cbRememberMe;

    FirebaseAuth mAuth;
    DatabaseReference reference;
    SharedPreferences sharedPreferences;
    SharedPreferences.Editor editor;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // Feature: Modern Splash Screen
        androidx.core.splashscreen.SplashScreen.installSplashScreen(this);

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        // Firebase init
        mAuth     = FirebaseAuth.getInstance();
        FirebaseDatabase db = FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/");
        
        // Feature 5: Offline Persistence (Queueing)
        try {
            db.setPersistenceEnabled(true);
        } catch (Exception e) {
            Log.d("FIREBASE", "Persistence already enabled");
        }

        reference = db.getReference("Users");
        
        // Enable offline persistence for faster loading
        reference.keepSynced(true);
        db.getReference("userDetails").keepSynced(true);

        updateWelcomeMessage();

        // If already logged in skip login screen
        if (mAuth.getCurrentUser() != null) {
            checkRoleAndRedirect(mAuth.getCurrentUser().getUid());
            return;
        }

        // Bind views
        etEmail          = findViewById(R.id.etEmail);
        etPassword       = findViewById(R.id.etPassword);
        btnLogin         = findViewById(R.id.btnLogin);
        btnSSO           = findViewById(R.id.btnSSO);
        tvRegisterLink   = findViewById(R.id.tvRegisterLink);
        tvForgotPassword = findViewById(R.id.tvForgotPassword);
        cbRememberMe     = findViewById(R.id.cbRememberMe);

        sharedPreferences = getSharedPreferences("LoginPrefs", MODE_PRIVATE);
        editor = sharedPreferences.edit();

        // Check if remember me was previously checked
        if (sharedPreferences.getBoolean("remember", false)) {
            etEmail.setText(sharedPreferences.getString("email", ""));
            etPassword.setText(sharedPreferences.getString("password", ""));
            cbRememberMe.setChecked(true);
        }

        // SSO Button placeholder
        btnSSO.setOnClickListener(v -> Toast.makeText(this, "SSO Login coming soon", Toast.LENGTH_SHORT).show());

        // Login button click
        btnLogin.setOnClickListener(v -> {
            if (etEmail.getText() == null || etPassword.getText() == null) return;

            String email    = etEmail.getText().toString().trim();
            String password = etPassword.getText().toString().trim();

            // Validation
            if (email.isEmpty()) {
                etEmail.setError("Email is required");
                return;
            }
            if (!android.util.Patterns.EMAIL_ADDRESS
                    .matcher(email).matches()) {
                etEmail.setError("Enter a valid email address");
                return;
            }
            if (password.isEmpty()) {
                etPassword.setError("Password is required");
                return;
            }
            if (password.length() < 6) {
                etPassword.setError("Password must be at least 6 characters");
                return;
            }

            Log.d("LOGIN", "Attempting login: " + email);

            // Firebase sign in
            mAuth.signInWithEmailAndPassword(email, password)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            if (mAuth.getCurrentUser() != null) {
                                String userId = mAuth.getCurrentUser().getUid();
                                Log.d("LOGIN", "Login success. UID: " + userId);

                                // Save credentials if Remember Me is checked
                                if (cbRememberMe.isChecked()) {
                                    editor.putBoolean("remember", true);
                                    editor.putString("email", email);
                                    editor.putString("password", password);
                                    editor.apply();
                                } else {
                                    editor.clear();
                                    editor.apply();
                                }

                                Toast.makeText(this,
                                        "Login successful!",
                                        Toast.LENGTH_SHORT).show();
                                checkRoleAndRedirect(userId);
                            }
                        } else {
                            String error = task.getException() != null
                                    ? task.getException().getMessage()
                                    : "Unknown error";
                            Log.e("LOGIN", "Login failed: " + error);
                            Toast.makeText(this,
                                    "Login failed: " + error,
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        });

        // Register link click
        tvRegisterLink.setOnClickListener(v -> {
            Log.d("LOGIN", "Navigating to Register Activity");
            Intent intent = new Intent(MainActivity.this, Register.class);
            startActivity(intent);
        });

        // Forgot password click
        tvForgotPassword.setOnClickListener(v -> {
            Log.d("LOGIN", "Navigating to Reset Activity");
            Intent intent = new Intent(MainActivity.this, Reset.class);
            startActivity(intent);
        });
    }

    // ─────────────────────────────────────────
    // CHECK USER ROLE AND REDIRECT
    // ─────────────────────────────────────────
    private void checkRoleAndRedirect(String userId) {
        Log.d("LOGIN", "Checking role for: " + userId);
        String userEmail = mAuth.getCurrentUser() != null ? mAuth.getCurrentUser().getEmail() : null;

        // Optimized: Check both "Users" and "userDetails" nodes for faster detection
        FirebaseDatabase db = FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/");
        
        // Try the UID path first
        db.getReference("Users").child(userId).get().addOnCompleteListener(task -> {
            if (task.isSuccessful() && task.getResult().exists()) {
                String role = task.getResult().child("role").getValue(String.class);
                String studentId = task.getResult().child("studentId").getValue(String.class);
                
                // If this is a real record (not a "STU-0000" placeholder), process it
                if (role != null && !role.isEmpty() && !"STU-0000".equals(studentId)) {
                    processRoleAndRedirect(task.getResult());
                    return;
                }
            }
            
            // If UID record not found OR it's just a default placeholder, search deeper
            searchByEmail(db, userId, userEmail);
        });
    }

    private void searchByEmail(FirebaseDatabase db, String userId, String userEmail) {
        if (userEmail == null) {
            saveDefaultStudentAndRedirect(userId, "No Email");
            return;
        }

        // Generate the formatted email key used in some registrations
        String formattedEmail = userEmail.replace(".", "_").replace("@", "_at_");

        // 1. Try direct path in userDetails (Legacy formatted email key)
        db.getReference("userDetails").child(formattedEmail).get().addOnCompleteListener(task0 -> {
            if (task0.isSuccessful() && task0.getResult().exists()) {
                Log.d("LOGIN", "Found user in userDetails via formatted key");
                processRoleAndRedirect(task0.getResult());
                return;
            }

            // 2. Search in "Users" by email field
            db.getReference("Users").orderByChild("email").equalTo(userEmail).get().addOnCompleteListener(task1 -> {
                if (task1.isSuccessful() && task1.getResult().exists()) {
                    for (com.google.firebase.database.DataSnapshot ds : task1.getResult().getChildren()) {
                        Log.d("LOGIN", "Found user in Users via email query");
                        processRoleAndRedirect(ds);
                        return;
                    }
                }
                
                // 3. Search in "userDetails" by email field
                db.getReference("userDetails").orderByChild("email").equalTo(userEmail).get().addOnCompleteListener(task2 -> {
                    if (task2.isSuccessful() && task2.getResult().exists()) {
                        for (com.google.firebase.database.DataSnapshot ds : task2.getResult().getChildren()) {
                            Log.d("LOGIN", "Found user in userDetails via email query");
                            processRoleAndRedirect(ds);
                            return;
                        }
                    }
                    // Finally, if not found anywhere
                    saveDefaultStudentAndRedirect(userId, userEmail);
                });
            });
        });
    }

    private void processRoleAndRedirect(com.google.firebase.database.DataSnapshot snapshot) {
        String rawRole = snapshot.child("role").getValue(String.class);
        String finalRole = (rawRole == null) ? "student" : rawRole;
        String normalizedRole = finalRole.trim().toLowerCase();
        
        // Device ID logic for students
        if (normalizedRole.equals("student")) {
            String currentDeviceId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
            String storedDeviceId = snapshot.child("deviceId").getValue(String.class);
            String userId = snapshot.getKey();
            
            if (storedDeviceId == null || storedDeviceId.isEmpty()) {
                // First time login, bind device
                if (userId != null) {
                    FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                        .getReference("Users").child(userId).child("deviceId").setValue(currentDeviceId);
                }
            } else if (!storedDeviceId.equals(currentDeviceId)) {
                // Device mismatch - Flag and Logout
                flagAccountAndLogout(snapshot, currentDeviceId);
                return;
            }
        }

        // Handle both "name" and "firstName/lastName" formats for speed and compatibility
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

        Log.d("LOGIN", "Detected Role: " + normalizedRole + " for " + finalName);

        Intent intent;
        switch (normalizedRole) {
            case "admin":
                intent = new Intent(MainActivity.this, AdminDash.class);
                intent.putExtra("adminName", finalName.isEmpty() ? "Admin" : finalName);
                intent.putExtra("adminEmail", email != null ? email : "");
                startActivity(intent);
                break;
            case "lecturer":
                intent = new Intent(MainActivity.this, LecturerDash.class);
                intent.putExtra("lecturerName", finalName.isEmpty() ? "Lecturer" : finalName);
                startActivity(intent);
                break;
            default:
                intent = new Intent(MainActivity.this, StudentDash.class);
                intent.putExtra("studentName", finalName.isEmpty() ? "Student" : finalName);
                startActivity(intent);
                break;
        }
        finish();
    }

    private void saveDefaultStudentAndRedirect(String userId, String email) {
        Log.d("LOGIN", "No data found — saving default student");
        String currentDeviceId = Settings.Secure.getString(getContentResolver(), Settings.Secure.ANDROID_ID);
        
        java.util.HashMap<String, Object> defaultData = new java.util.HashMap<>();
        defaultData.put("name", email);
        defaultData.put("email", email);
        defaultData.put("studentId", "STU-0000");
        defaultData.put("role", "student");
        defaultData.put("deviceId", currentDeviceId);

        reference.child(userId).setValue(defaultData);
        startActivity(new Intent(MainActivity.this, StudentDash.class));
        finish();
    }

    private void updateWelcomeMessage() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int timeOfDay = c.get(java.util.Calendar.HOUR_OF_DAY);
        String greeting;

        if (timeOfDay < 12) greeting = "Good Morning";
        else if (timeOfDay < 16) greeting = "Good Afternoon";
        else greeting = "Good Evening";

        // Find sub-header or title and update
        // We'll update the title with the greeting
        Log.d("UI", greeting + " User!");
    }

    private void flagAccountAndLogout(com.google.firebase.database.DataSnapshot snapshot, String currentDeviceId) {
        String userId = snapshot.getKey();
        String email = snapshot.child("email").getValue(String.class);
        String storedDeviceId = snapshot.child("deviceId").getValue(String.class);

        Log.e("SECURITY", "Device mismatch for " + email + ". Stored: " + storedDeviceId + ", Current: " + currentDeviceId);

        // Flag the account in Firebase
        if (userId != null) {
            DatabaseReference userRef = FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Users").child(userId);
            userRef.child("isFlagged").setValue(true);
            userRef.child("lastIntrusionDevice").setValue(currentDeviceId);
            
            // Log alert for lecturer/admin
            java.util.HashMap<String, Object> alert = new java.util.HashMap<>();
            alert.put("message", "Unauthorized device access attempt for " + email);
            alert.put("timestamp", System.currentTimeMillis());
            alert.put("userId", userId);
            alert.put("attemptedDevice", currentDeviceId);
            
            FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                .getReference("Alerts").push().setValue(alert);
        }

        // Sign out and show error
        mAuth.signOut();
        Toast.makeText(this, "Not your device! Access denied.", Toast.LENGTH_LONG).show();
    }
}