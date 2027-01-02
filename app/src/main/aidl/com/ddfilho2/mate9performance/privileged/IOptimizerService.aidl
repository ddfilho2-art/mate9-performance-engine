package com.ddfilho2.mate9performance.privileged;

interface IOptimizerService {
    void destroy() = 16777114;
    String getRuntimeIdentity() = 1;
    String scanCpuGpuControls() = 2;
    String optimizePackage(String packageName) = 3;
    String resetPackageOptimization(String packageName) = 4;
}
