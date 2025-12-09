# AIGC Server Start Script for Windows
# 设置错误处理
$ErrorActionPreference = "Stop"

Write-Host "====================================" -ForegroundColor Cyan
Write-Host "   AIGC Server Startup" -ForegroundColor Cyan
Write-Host "====================================" -ForegroundColor Cyan
Write-Host ""

# Change to script directory
Set-Location $PSScriptRoot

# 检查关键模块是否存在
function Test-CriticalModules {
    $criticalModules = @(
        "@volcengine\openapi",
        "@volcengine\tos-sdk",
        "koa",
        "koa-bodyparser",
        "koa2-cors",
        "node-fetch",
        "uuid"
    )
    
    $missingModules = @()
    foreach ($module in $criticalModules) {
        $modulePath = Join-Path "node_modules" $module
        if (-not (Test-Path $modulePath)) {
            $missingModules += $module
        }
    }
    
    if ($missingModules.Count -gt 0) {
        Write-Host "检测到缺失的依赖模块: $($missingModules -join ', ')" -ForegroundColor Yellow
        return $false
    }
    return $true
}

Write-Host "[1/2] Checking dependencies..." -ForegroundColor Yellow

$needInstall = $false

if (-not (Test-Path "node_modules")) {
    Write-Host "未检测到 node_modules 目录，需要安装依赖" -ForegroundColor Yellow
    $needInstall = $true
} else {
    # 检查关键模块是否完整
    if (-not (Test-CriticalModules)) {
        Write-Host "依赖不完整，需要重新安装" -ForegroundColor Yellow
        $needInstall = $true
    } else {
        Write-Host "依赖检查通过，跳过安装" -ForegroundColor Green
    }
}

if ($needInstall) {
    Write-Host "开始安装依赖..." -ForegroundColor Yellow
    
    # 检查是否安装了 yarn
    $yarnInstalled = $null -ne (Get-Command yarn -ErrorAction SilentlyContinue)
    
    if ($yarnInstalled) {
        Write-Host "使用 yarn 安装依赖..." -ForegroundColor Cyan
        # 清理缓存并强制重装
        yarn cache clean --force
        yarn install --force --network-timeout 100000
    } else {
        Write-Host "使用 npm 安装依赖..." -ForegroundColor Cyan
        # 清理缓存并强制重装，使用 legacy-peer-deps 兼容 Node.js 20.x
        npm cache clean --force
        npm install --force --legacy-peer-deps --loglevel verbose
    }
    
    if ($LASTEXITCODE -ne 0) {
        Write-Host ""
        Write-Host "依赖安装失败！请检查 Node.js 和包管理器是否正确安装" -ForegroundColor Red
        Read-Host "按 Enter 键退出"
        exit 1
    }
    
    # 再次验证关键模块是否安装成功
    if (-not (Test-CriticalModules)) {
        Write-Host ""
        Write-Host "依赖安装后仍有模块缺失，请检查网络或包源配置" -ForegroundColor Red
        Read-Host "按 Enter 键退出"
        exit 1
    }
    
    Write-Host "依赖安装成功！" -ForegroundColor Green
}

Write-Host ""
Write-Host "[2/2] Starting server..." -ForegroundColor Yellow
Write-Host "服务地址: http://localhost:3001" -ForegroundColor Green
Write-Host "按 Ctrl+C 停止服务" -ForegroundColor Gray
Write-Host ""

# 检查是否安装了 yarn
$yarnInstalled = $null -ne (Get-Command yarn -ErrorAction SilentlyContinue)

try {
    if ($yarnInstalled) {
        yarn dev
    } else {
        npm run dev
    }
}
catch {
    Write-Host ""
    Write-Host "服务启动失败！" -ForegroundColor Red
    Write-Host "错误信息: $_" -ForegroundColor Red
    Read-Host "按 Enter 键退出"
    exit 1
}

if ($LASTEXITCODE -ne 0) {
    Write-Host ""
    Write-Host "服务启动失败！" -ForegroundColor Red
    Read-Host "按 Enter 键退出"
    exit 1
}

