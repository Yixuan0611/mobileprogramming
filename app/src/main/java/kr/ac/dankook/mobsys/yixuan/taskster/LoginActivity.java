package kr.ac.dankook.mobsys.yixuan.taskster;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.widget.Button;
import android.widget.EditText;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.gms.auth.api.signin.GoogleSignIn;
import com.google.android.gms.auth.api.signin.GoogleSignInAccount;
import com.google.android.gms.auth.api.signin.GoogleSignInClient;
import com.google.android.gms.auth.api.signin.GoogleSignInOptions;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.tasks.Task;
import com.google.android.material.snackbar.Snackbar;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public class LoginActivity extends AppCompatActivity {
    private static final int RC_SIGN_IN = 100;

    private FirebaseAuth mAuth;
    private GoogleSignInClient googleSignInClient;

    private EditText emailInput;
    private EditText passwordInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        mAuth = FirebaseAuth.getInstance();

        FirebaseUser currentUser = mAuth.getCurrentUser();
        if (currentUser != null) {
            navigateToMainActivity(currentUser);
            return;
        }

        GoogleSignInOptions gso = new GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(getString(R.string.default_web_client_id))
                .requestEmail()
                .build();

        googleSignInClient = GoogleSignIn.getClient(this, gso);

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);

        Button emailSignInButton = findViewById(R.id.emailSignInButton);
        Button registerButton = findViewById(R.id.registerButton);
        findViewById(R.id.googleSignInButton).setOnClickListener(v -> signInWithGoogle());

        emailSignInButton.setOnClickListener(v -> signInWithEmail());
        registerButton.setOnClickListener(v -> registerWithEmail());
    }

    private void signInWithGoogle() {
        Intent signInIntent = googleSignInClient.getSignInIntent();
        startActivityForResult(signInIntent, RC_SIGN_IN);
    }

    private void signInWithEmail() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            showSnackbar("Please fill in both fields");
            return;
        }

        mAuth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            String userEmail = user.getEmail();
                            String userKey = (userEmail != null && !userEmail.isEmpty()) ? userEmail : user.getUid();

                            SharedPreferences sharedPreferences = getSharedPreferences("app_preferences", MODE_PRIVATE);
                            SharedPreferences.Editor editor = sharedPreferences.edit();

                            editor.putBoolean("isFirstLogin_" + userKey, true);
                            editor.putBoolean("hasReopenedApp_" + userKey, false);
                            editor.apply();

                            Log.d("LoginActivity", "Email Sign-In: isFirstLogin flag set for userKey: " + userKey);

                            navigateToMainActivity(user);
                        }
                    } else {
                        showSnackbar("Authentication failed: Wrong username or password");
                    }
                });
    }

    private void registerWithEmail() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString().trim();

        if (email.isEmpty() || password.isEmpty()) {
            showSnackbar("Please fill in both fields");
            return;
        }

        mAuth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            String userEmail = user.getEmail();
                            String userKey = (userEmail != null && !userEmail.isEmpty()) ? userEmail : user.getUid();

                            SharedPreferences sharedPreferences = getSharedPreferences("app_preferences", MODE_PRIVATE);
                            SharedPreferences.Editor editor = sharedPreferences.edit();
                            editor.putBoolean("isFirstLogin_" + userKey, true);
                            editor.putBoolean("hasReopenedApp_" + userKey, false);
                            editor.apply();
                            Log.d("LoginActivity", "isFirstLogin flag set for userKey: " + userKey);

                            navigateToMainActivity(user);
                        }
                    } else {
                        showSnackbar("Registration failed: " + task.getException().getMessage());
                    }
                });
    }

    private void firebaseAuthWithGoogle(GoogleSignInAccount account) {
        AuthCredential credential = GoogleAuthProvider.getCredential(account.getIdToken(), null);
        mAuth.signInWithCredential(credential)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        FirebaseUser user = mAuth.getCurrentUser();
                        if (user != null) {
                            String userEmail = user.getEmail();
                            String userKey = (userEmail != null && !userEmail.isEmpty()) ? userEmail : user.getUid();

                            SharedPreferences sharedPreferences = getSharedPreferences("app_preferences", MODE_PRIVATE);
                            SharedPreferences.Editor editor = sharedPreferences.edit();
                            editor.putBoolean("isFirstLogin_" + userKey, true);
                            editor.putBoolean("hasReopenedApp_" + userKey, false);
                            editor.apply();

                            Log.d("LoginActivity", "isFirstLogin flag set for userKey: " + userKey);

                            navigateToMainActivity(user);
                        }
                    } else {
                        showSnackbar("Authentication Failed.");
                    }
                });
    }


    private void navigateToMainActivity(FirebaseUser user) {
        if (user != null) {
            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        }
    }

    private void showSnackbar(String message) {
        Snackbar.make(findViewById(android.R.id.content), message, Snackbar.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == RC_SIGN_IN) {
            Task<GoogleSignInAccount> task = GoogleSignIn.getSignedInAccountFromIntent(data);
            try {
                GoogleSignInAccount account = task.getResult(ApiException.class);
                if (account != null) {
                    firebaseAuthWithGoogle(account);
                }
            } catch (ApiException e) {
                showSnackbar("Google Sign-In failed: " + e.getMessage());
            }
        }
    }

    private void handleSuccessfulLogin(FirebaseUser user) {
        if (user != null) {
            String userEmail = user.getEmail();
            String userKey = (userEmail != null && !userEmail.isEmpty()) ? userEmail : user.getUid();

            SharedPreferences sharedPreferences = getSharedPreferences("app_preferences", MODE_PRIVATE);
            SharedPreferences.Editor editor = sharedPreferences.edit();
            editor.putBoolean("isFirstLogin_" + userKey, true);
            editor.putBoolean("hasReopenedApp_" + userKey, false);
            editor.apply();

            Log.d("LoginActivity", "isFirstLogin flag set for userKey: " + userKey);

            Intent intent = new Intent(LoginActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        }
    }
}
