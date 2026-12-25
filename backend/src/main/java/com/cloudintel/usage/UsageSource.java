package com.cloudintel.usage;

import com.cloudintel.connection.Connection;
import java.time.LocalDate;
import java.util.List;

/** Reads daily usage from one kind of account. Add Azure or Google Cloud by adding an implementation. */
interface UsageSource {

    boolean supports(Connection connection);

    /** Rows from {@code from} up to but not including {@code to}. */
    List<UsageRow> fetch(Connection connection, LocalDate from, LocalDate to);
}
