package com.example.booknest3

import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var bottomNav: BottomNavigationView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        auth = FirebaseAuth.getInstance()
        bottomNav = findViewById(R.id.bottom_nav)

        // This listener handles visibility changes for all subsequent navigation (e.g., back press).
        supportFragmentManager.addOnBackStackChangedListener { 
            updateBottomNavVisibility()
        }

        // Set the initial fragment without adding it to the back stack.
        if (savedInstanceState == null) {
            if (auth.currentUser == null) {
                replaceFragment(LoginFragment(), false)
            } else {
                replaceFragment(HomeFragment(), false)
                bottomNav.selectedItemId = R.id.nav_home
            }
        }

        bottomNav.setOnItemSelectedListener { item ->
            val selectedFragment: Fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_bookmark -> BookmarksFragment()
                R.id.nav_edit -> DraftListFragment()
                R.id.nav_download -> DownloadsFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> HomeFragment()
            }
            replaceFragment(selectedFragment, false) // Do not add main tabs to backstack
            true
        }
    }

    override fun onResume() {
        super.onResume()
        // ** THE DEFINITIVE FIX, PART 1: Check visibility when the activity resumes. **
        // This guarantees the check runs after the initial fragment is in place.
        updateBottomNavVisibility()
    }

    fun replaceFragment(fragment: Fragment, addToBackStack: Boolean = true) {
        val transaction = supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, fragment)

        if (addToBackStack) {
            transaction.addToBackStack(fragment.javaClass.simpleName)
        }

        transaction.commit()
    }

    // ** THE DEFINITIVE FIX, PART 2: The single source of truth for visibility. **
    private fun updateBottomNavVisibility() {
        val currentFragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        
        // List of fragments where the bottom nav should be hidden.
        val shouldHide = currentFragment is LoginFragment || 
                         currentFragment is SignupFragment || 
                         currentFragment is EditDraftFragment

        bottomNav.visibility = if (shouldHide) View.GONE else View.VISIBLE
    }

    fun navigateToHome() {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        replaceFragment(HomeFragment(), false)
        bottomNav.selectedItemId = R.id.nav_home
    }
}
