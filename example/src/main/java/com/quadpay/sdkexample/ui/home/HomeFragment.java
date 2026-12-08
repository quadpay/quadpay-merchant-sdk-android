package com.quadpay.sdkexample.ui.home;


import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.util.Log;
import androidx.annotation.Nullable;
import androidx.annotation.NonNull;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;
import android.widget.Button;
import com.quadpay.quadpay.QuadPayCheckoutResult;
import com.quadpay.quadpay.QuadPayCheckoutResultCallback;
import com.quadpay.quadpay.QuadPay;
import com.quadpay.quadpay.QuadPayCheckoutDetails;
import com.quadpay.sdkexample.R;

public class HomeFragment extends Fragment {

    private HomeViewModel homeViewModel;

    // Dev merchants, one per flow, so the buttons can be switched without rebuilding.
    // (sandbox merchant 5898b9a9-46bb-4647-92ed-52643d019d8c is intentionally unused)
    private static final String DEV_LEGACY_MERCHANT = "1089d7f9-abf4-431f-9bef-bbcc55fd0f1e";
    private static final String DEV_GR4VY_V2_MERCHANT = "fce6a5e1-0ca4-4a0d-b2f2-bd21aa3f7cb2";

    private static void useMerchant(String merchantId) {
        QuadPay.initialize(new QuadPay.Configuration.Builder(merchantId)
                .setEnvironment(QuadPay.Environment.CI)
                .setLocale(QuadPay.Locale.US)
                .build());
    }


    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        homeViewModel =
                ViewModelProviders.of(this).get(HomeViewModel.class);
        View root = inflater.inflate(R.layout.fragment_home, container, false);
        final TextView textView = root.findViewById(R.id.text_home);
        homeViewModel.getText().observe(getViewLifecycleOwner(), new Observer<String>() {
            @Override
            public void onChanged(@Nullable String s) {
                textView.setText(s);
            }
        });

        Button button = root.findViewById(R.id.button);
        final QuadPayCheckoutDetails details = new QuadPayCheckoutDetails();
        details.amount = "100";
        details.customerFirstName = "Quincy";
        details.merchantReference = "customer-order-492101";
        details.customerEmail = "paul.sauer+mobile-sdk-example@quadpay.com";
        details.customerLastName = "Payman";
        details.customerPhoneNumber = "+18146225937";
        details.customerAddressLine1 = "240 Meeker Ave";
        details.customerAddressLine2 = "Apt 35";
        details.customerPostalCode = "11211";
        details.customerCity = "Brooklyn";
        details.customerState = "NY";
        details.customerCountry = "US";
        details.merchantFeeForPaymentPlan = "1.0";
        details.checkoutFlow = "express";

        button.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Log.d("SDKExample", "Starting activity");
                // Legacy flow: result delivered to MainActivity.onActivityResult
                useMerchant(DEV_LEGACY_MERCHANT);
                QuadPay.startVirtualCheckout(getActivity(), details);
            }
        });

        Button buttonV2 = root.findViewById(R.id.button_v2);
        buttonV2.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                Log.d("SDKExample", "Starting v2 checkout");
                // v2 flow: result delivered to the callback below
                useMerchant(DEV_GR4VY_V2_MERCHANT);
                QuadPay.startVirtualCheckoutV2(getActivity(), details, new QuadPayCheckoutResultCallback() {
                    @Override
                    public void onResult(@NonNull QuadPayCheckoutResult result) {
                        if (!isAdded()) {
                            // Original host fragment was detached (e.g. activity recreated); nothing to show.
                            return;
                        }
                        String message;
                        switch (result.getStatus()) {
                            case SUCCESS:
                                message = result.getTokenizedPayment() != null
                                        ? "Tokenized " + result.getTokenizedPayment().getBrand()
                                            + " ending " + result.getTokenizedPayment().getLast4()
                                        : "Raw card";
                                message += " for order " + result.getOrderId();
                                break;
                            case FAILURE:
                                message = "Failed: " + result.getError().getCode()
                                        + " - " + result.getError().getMessage();
                                break;
                            default:
                                message = "Cancelled";
                        }
                        new androidx.appcompat.app.AlertDialog.Builder(requireActivity())
                                .setTitle("QuadPaySDK")
                                .setMessage(message)
                                .setPositiveButton(android.R.string.ok, null)
                                .show();
                    }
                });
            }
        });

        return root;
    }
}