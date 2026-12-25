package com.cloudintel.usage;

import java.util.Map;
import java.util.regex.Pattern;

/** AWS billing writes the region as a prefix of the usage type, such as USW2-BoxUsage:t3.medium. */
final class AwsRegions {

    private static final Pattern PREFIX = Pattern.compile("^([A-Z]{2,3}\\d?)-");

    private static final Map<String, String> REGIONS = Map.ofEntries(
            Map.entry("USE1", "us-east-1"),
            Map.entry("USE2", "us-east-2"),
            Map.entry("USW1", "us-west-1"),
            Map.entry("USW2", "us-west-2"),
            Map.entry("CAN1", "ca-central-1"),
            Map.entry("EU", "eu-west-1"),
            Map.entry("EUW1", "eu-west-1"),
            Map.entry("EUW2", "eu-west-2"),
            Map.entry("EUW3", "eu-west-3"),
            Map.entry("EUC1", "eu-central-1"),
            Map.entry("EUN1", "eu-north-1"),
            Map.entry("EUS1", "eu-south-1"),
            Map.entry("APN1", "ap-northeast-1"),
            Map.entry("APN2", "ap-northeast-2"),
            Map.entry("APN3", "ap-northeast-3"),
            Map.entry("APS1", "ap-southeast-1"),
            Map.entry("APS2", "ap-southeast-2"),
            Map.entry("APS3", "ap-south-1"),
            Map.entry("APE1", "ap-east-1"),
            Map.entry("SAE1", "sa-east-1"),
            Map.entry("MES1", "me-south-1"),
            Map.entry("AFS1", "af-south-1"));

    private AwsRegions() {}

    static String fromUsageType(String usageType) {
        var matcher = PREFIX.matcher(usageType);
        if (!matcher.find()) {
            // us-east-1 and global services are both billed without a prefix.
            return "us-east-1 or global";
        }
        return REGIONS.getOrDefault(matcher.group(1), "other");
    }
}
