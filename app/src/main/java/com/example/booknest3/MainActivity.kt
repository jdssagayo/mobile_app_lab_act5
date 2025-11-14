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

        supportFragmentManager.addOnBackStackChangedListener { 
            updateBottomNavVisibility()
        }

        // This is the definitive fix for the publishing crash.
        // It listens for a signal from the dialog and handles navigation here.
        supportFragmentManager.setFragmentResultListener("bookPublished", this) { _, _ ->
            navigateToHome()
        }

        if (savedInstanceState == null) {
            if (auth.currentUser == null) {
                replaceFragment(LoginFragment(), false)
            } else {
                replaceFragment(HomeFragment(), false)
                bottomNav.selectedItemId = R.id.nav_home
            }
        }

        bottomNav.setOnItemSelectedListener { item ->
            val currentFragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
            val selectedFragment: Fragment = when (item.itemId) {
                R.id.nav_home -> HomeFragment()
                R.id.nav_bookmark -> BookmarksFragment()
                R.id.nav_edit -> DraftListFragment()
                R.id.nav_download -> DownloadsFragment()
                R.id.nav_profile -> ProfileFragment()
                else -> HomeFragment()
            }
            
            if (currentFragment?.javaClass != selectedFragment.javaClass) {
                 replaceFragment(selectedFragment, false)
            }
            true
        }
        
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

    private fun updateBottomNavVisibility() {
        val currentFragment = supportFragmentManager.findFragmentById(R.id.fragment_container)
        if (currentFragment is LoginFragment || currentFragment is SignupFragment || currentFragment is EditDraftFragment) {
            bottomNav.visibility = View.GONE
        } else {
            bottomNav.visibility = View.VISIBLE
        }
    }

    fun navigateToHome() {
        supportFragmentManager.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        replaceFragment(HomeFragment(), false)
        bottomNav.selectedItemId = R.id.nav_home
    }
}
