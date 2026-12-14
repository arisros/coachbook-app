package com.coachbook.frontend.web;

import com.coachbook.frontend.master.Coach;
import com.coachbook.frontend.master.Customer;
import com.coachbook.frontend.master.Sport;
import com.coachbook.frontend.master.Venue;
import com.coachbook.frontend.transaction.TrainingPackage;
import java.util.List;

// One line of a search-as-you-type list: the label the person sees and the id the form sends.
public record PickerOption(Long id, String label) {

    public static List<PickerOption> coaches(List<Coach> coaches) {
        return coaches.stream()
                .map(coach -> new PickerOption(coach.coachId(), coach.coachName()))
                .toList();
    }

    public static List<PickerOption> sports(List<Sport> sports) {
        return sports.stream()
                .map(sport -> new PickerOption(sport.sportId(), sport.sportName()))
                .toList();
    }

    public static List<PickerOption> venues(List<Venue> venues) {
        return venues.stream()
                .map(venue -> new PickerOption(venue.venueId(), venue.venueName()))
                .toList();
    }

    public static List<PickerOption> customers(List<Customer> customers) {
        return customers.stream()
                .map(customer -> new PickerOption(
                        customer.customerId(), customer.customerName() + " (" + customer.customerNumber() + ")"))
                .toList();
    }

    public static List<PickerOption> packages(List<TrainingPackage> packages) {
        return packages.stream()
                .map(p -> new PickerOption(
                        p.packageId(), p.packageName() + ", " + p.coach().coachName() + " (" + p.packageNumber() + ")"))
                .toList();
    }
}
