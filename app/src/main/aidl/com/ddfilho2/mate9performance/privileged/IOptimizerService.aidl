package com.ddfilho2.mate9performance.privileged;

interface IOptimizerService {
    void destroy() = 16777114;
    String getRuntimeIdentity();
    String scanCpuGpuControls();
    String optimizePackage(String packageName);
    String resetPackageOptimization(String packageName);
}
