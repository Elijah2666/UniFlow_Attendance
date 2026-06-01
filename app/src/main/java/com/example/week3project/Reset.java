package com.example.week3project;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import android.widget.Toast;
import com.google.firebase.auth.FirebaseAuth;

public class Reset extends AppCompatActivity {
    Button btnreset,btnBackToLogin;
    EditText txtresetemail;
    FirebaseAuth mAuth;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_reset);
        btnreset = findViewById(R.id.btnreset);
        btnBackToLogin = findViewById(R.id.btnBackToLogin);
        txtresetemail = findViewById(R.id.txtresetemail);

        mAuth = FirebaseAuth.getInstance();

        btnreset.setOnClickListener(v -> {
            String email = txtresetemail.getText().toString().trim();
            if (email.isEmpty()) {
                txtresetemail.setError("Email is required");
                return;
            }

            mAuth.sendPasswordResetEmail(email)
                    .addOnCompleteListener(task -> {
                        if (task.isSuccessful()) {
                            Toast.makeText(Reset.this,
                                    "Reset email sent!",
                                    Toast.LENGTH_SHORT).show();
                            finish();
                        } else {
                            String error = task.getException() != null ? task.getException().getMessage() : "Unknown error";
                            Toast.makeText(Reset.this,
                                    "Error: " + error,
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        });

        btnBackToLogin.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(Reset.this,MainActivity.class);
                startActivity(intent);
                finish();
            }
        });


        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }
}