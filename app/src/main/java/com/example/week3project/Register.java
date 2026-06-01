package com.example.week3project;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.database.FirebaseDatabase;

import java.util.HashMap;

public class Register extends AppCompatActivity {
    Button btncreate, btnbacklogin;
    EditText txtfname,txtlname,txtemail,txtpassword,txtconfirmpassword, txtstudentId;
    Spinner spinnerRole;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_register);
        btncreate =findViewById(R.id.btncreate);
        btnbacklogin =findViewById(R.id.btnbacklogin);
        txtfname =findViewById(R.id.txtfname);
        txtlname =findViewById(R.id.txtlname);
        txtstudentId = findViewById(R.id.txtstudentId);
        txtemail =findViewById(R.id.txtemail);
        txtpassword =findViewById(R.id.txtpassword);
        txtconfirmpassword =findViewById(R.id.txtconfirmpassword);
        spinnerRole = findViewById(R.id.spinnerRole);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(this,
                R.array.user_roles, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerRole.setAdapter(adapter);

        // Pre-select role if passed from AdminDash
        if (getIntent().hasExtra("preselectRole")) {
            String preselect = getIntent().getStringExtra("preselectRole");
            if (preselect != null) {
                for (int i = 0; i < spinnerRole.getCount(); i++) {
                    if (spinnerRole.getItemAtPosition(i).toString().equalsIgnoreCase(preselect)) {
                        spinnerRole.setSelection(i);
                        break;
                    }
                }
            }
        }


        btnbacklogin.setOnClickListener(v -> {
            Intent intent = new Intent(Register.this, MainActivity.class);
            startActivity(intent);
            finish();
        });


        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        btncreate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String fname = txtfname.getText().toString().trim();
                String lname = txtlname.getText().toString().trim();
                String studentId = txtstudentId.getText().toString().trim();
                String email = txtemail.getText().toString().trim();
                String password = txtpassword.getText().toString().trim();
                String confirmPassword = txtconfirmpassword.getText().toString().trim();
                String role = spinnerRole.getSelectedItem().toString();

                // Check empty fields
                if (fname.isEmpty()) {
                    txtfname.setError("Enter first name");
                    return;
                }
                if (studentId.isEmpty()) {
                    txtstudentId.setError("Enter Student ID");
                    return;
                }
                if (email.isEmpty()) {
                    txtemail.setError("Enter email");
                    return;
                }

                // Check password match
                if (!password.equals(confirmPassword)) {
                    txtconfirmpassword.setError("Passwords do not match");
                    return;
                }
                if (password.length() < 6) {
                    txtpassword.setError("Password must be at least 6 characters");
                    return;
                }

                // Create Firebase user
                FirebaseAuth.getInstance()
                        .createUserWithEmailAndPassword(email, password)
                        .addOnCompleteListener(task -> {
                            if (task.isSuccessful()) {
                                if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                                    String userId = FirebaseAuth.getInstance().getCurrentUser().getUid();

                                    // User details
                                    HashMap<String, Object> map = new HashMap<>();
                                    map.put("name", fname + " " + lname);
                                    map.put("email", email);
                                    map.put("studentId", studentId);
                                    map.put("role", role);

                                    // Save to Realtime Database
                                    FirebaseDatabase.getInstance("https://week-3-project-99ea4-default-rtdb.europe-west1.firebasedatabase.app/")
                                            .getReference("Users")
                                            .child(userId)
                                            .setValue(map)
                                            .addOnCompleteListener(dbTask -> {
                                                if (dbTask.isSuccessful()) {
                                                    Toast.makeText(getApplicationContext(),
                                                            "User Created Successfully",
                                                            Toast.LENGTH_SHORT).show();
                                                    Intent intent = new Intent(Register.this, MainActivity.class);
                                                    startActivity(intent);
                                                    finish();
                                                } else {
                                                    String error = dbTask.getException() != null ? dbTask.getException().getMessage() : "Database Error";
                                                    Toast.makeText(getApplicationContext(),
                                                            "Database Error: " + error,
                                                            Toast.LENGTH_SHORT).show();
                                                }
                                            });
                                }
                            } else {
                                String error = task.getException() != null ? task.getException().getMessage() : "Registration failed";
                                Toast.makeText(getApplicationContext(),
                                        error,
                                        Toast.LENGTH_LONG).show();
                            }
                        });

            }
        });
    }
}