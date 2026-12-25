package com.cloudintel.usage;

import com.cloudintel.connection.Connection;
import com.cloudintel.connection.Provider;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import org.springframework.stereotype.Component;

/** Makes up realistic usage so the app can be tried without a cloud account. The same day always gets the same cost. */
@Component
class DemoUsageSource implements UsageSource {

    /**
     * @param daily average cost per day in USD
     * @param unitPrice price of one unit, used to work out the quantity
     * @param weekend share of the weekday cost used at weekends
     * @param growth cost change over 180 days, such as 0.3 for 30% more
     * @param spike cost multiplier on the days 5 to 8 days ago, or 1 for none
     */
    private record Item(
            String service,
            String region,
            String usageType,
            String unit,
            double daily,
            double unitPrice,
            double weekend,
            double growth,
            double spike) {}

    private static final Map<Provider, List<Item>> ITEMS = Map.of(
            Provider.AWS,
            List.of(
                    new Item("Amazon Elastic Compute Cloud - Compute", "us-east-1", "USE1-BoxUsage:m6i.xlarge", "Hrs", 92, 0.192, 0.94, 0.12, 1),
                    new Item("Amazon Elastic Compute Cloud - Compute", "us-east-1", "USE1-BoxUsage:t2.large", "Hrs", 31, 0.0928, 1, 0, 1),
                    new Item("Amazon Elastic Compute Cloud - Compute", "eu-west-1", "EU-BoxUsage:c4.2xlarge", "Hrs", 26, 0.453, 0.9, 0, 1),
                    new Item("EC2 - Other", "us-east-1", "USE1-EBS:VolumeUsage.gp2", "GB-Mo", 24, 0.10, 1, 0.1, 1),
                    new Item("EC2 - Other", "us-east-1", "USE1-NatGateway-Bytes", "GB", 19, 0.045, 0.7, 0.4, 1),
                    new Item("EC2 - Other", "us-east-1", "USE1-NatGateway-Hours", "Hrs", 3.2, 0.045, 1, 0, 1),
                    new Item("EC2 - Other", "us-east-1", "USE1-EBS:SnapshotUsage", "GB-Mo", 11, 0.05, 1, 0.5, 1),
                    new Item("Amazon Virtual Private Cloud", "us-east-1", "USE1-PublicIPv4:IdleAddress", "Hrs", 1.8, 0.005, 1, 0, 1),
                    new Item("Amazon Relational Database Service", "us-east-1", "USE1-InstanceUsage:db.r6g.xlarge", "Hrs", 48, 0.43, 1, 0.05, 1),
                    new Item("Amazon Simple Storage Service", "us-east-1", "USE1-TimedStorage-ByteHrs", "GB-Mo", 22, 0.023, 1, 0.35, 1),
                    new Item("AWS Lambda", "us-east-1", "USE1-Lambda-GB-Second", "Lambda-GB-Second", 14, 0.0000166667, 0.6, 0.25, 3.4),
                    new Item("AmazonCloudWatch", "us-east-1", "USE1-DataProcessing-Bytes", "GB", 9, 0.5, 0.7, 0.2, 2.6)),
            Provider.AZURE,
            List.of(
                    new Item("Virtual Machines", "eastus", "D4s v5", "1 Hour", 68, 0.192, 0.95, 0.08, 1),
                    new Item("Azure SQL Database", "eastus", "General Purpose vCore", "1 Hour", 37, 0.25, 1, 0.05, 1),
                    new Item("Storage", "eastus", "Hot LRS Data Stored", "1 GB/Month", 15, 0.018, 1, 0.3, 1),
                    new Item("Azure Kubernetes Service", "westeurope", "Standard Uptime SLA", "1 Hour", 12, 0.10, 1, 0, 1),
                    new Item("Bandwidth", "westeurope", "Standard Data Transfer Out", "1 GB", 8, 0.087, 0.6, 0.2, 1),
                    new Item("Log Analytics", "eastus", "Pay-as-you-go Data Ingestion", "1 GB", 10, 2.3, 0.7, 0.15, 1)),
            Provider.GCP,
            List.of(
                    new Item("Compute Engine", "us-central1", "N2 Instance Core", "hour", 44, 0.0316, 0.95, 0.1, 1),
                    new Item("BigQuery", "us", "Analysis", "tebibyte", 29, 6.25, 0.4, 0.45, 2.8),
                    new Item("Cloud SQL", "us-central1", "PostgreSQL vCPU", "hour", 21, 0.0413, 1, 0, 1),
                    new Item("Cloud Storage", "us-central1", "Standard Storage", "gibibyte month", 11, 0.02, 1, 0.25, 1),
                    new Item("Networking", "us-central1", "Network Internet Data Transfer Out", "gibibyte", 6, 0.12, 0.6, 0.1, 1)));

    private final Clock clock;

    DemoUsageSource(Clock clock) {
        this.clock = clock;
    }

    @Override
    public boolean supports(Connection connection) {
        return connection.demo();
    }

    @Override
    public List<UsageRow> fetch(Connection connection, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock);
        List<UsageRow> rows = new ArrayList<>();
        for (Item item : ITEMS.get(connection.provider())) {
            for (LocalDate day = from; day.isBefore(to); day = day.plusDays(1)) {
                rows.add(row(item, day, today.toEpochDay() - day.toEpochDay()));
            }
        }
        return rows;
    }

    private static UsageRow row(Item item, LocalDate day, long daysAgo) {
        double noise = 1 + (new Random(day.toEpochDay() * 31 + item.usageType().hashCode()).nextDouble() - 0.5) * 0.08;
        boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
        boolean spiking = daysAgo >= 5 && daysAgo <= 8;
        double cost = item.daily()
                * noise
                * (weekend ? item.weekend() : 1)
                * (1 - item.growth() * daysAgo / 180.0)
                * (spiking ? item.spike() : 1);
        return new UsageRow(
                day,
                item.service(),
                item.region(),
                item.usageType(),
                decimal(cost),
                decimal(cost / item.unitPrice()),
                item.unit());
    }

    private static BigDecimal decimal(double value) {
        return BigDecimal.valueOf(value).setScale(6, RoundingMode.HALF_UP);
    }
}
