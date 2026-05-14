package com.willb.batteryhealth.shizuku;

interface IPrivilegedBatteryService {
    void destroy() = 16777114;
    Bundle readBatteryDetails() = 1;
}
