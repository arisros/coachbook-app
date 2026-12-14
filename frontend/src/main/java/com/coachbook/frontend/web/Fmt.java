package com.coachbook.frontend.web;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import org.springframework.stereotype.Component;

// Text formats for templates, used as ${@fmt.date(...)}.
@Component("fmt")
public class Fmt {

    private static final Locale ID = Locale.forLanguageTag("id-ID");
    private static final DateTimeFormatter SHORT_DATE = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", ID);

    public String date(String iso) {
        return iso == null ? "" : LocalDate.parse(iso).format(SHORT_DATE);
    }

    public String dateTime(String iso) {
        return iso == null ? "" : LocalDateTime.parse(iso).format(DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", ID));
    }

    public String rupiah(BigDecimal amount) {
        return amount == null ? "" : "Rp" + NumberFormat.getIntegerInstance(ID).format(amount);
    }

    // 07:00 and 08:30 as "07:00 sampai 08:30".
    public String range(String start, String end) {
        return start + " sampai " + end;
    }
}
