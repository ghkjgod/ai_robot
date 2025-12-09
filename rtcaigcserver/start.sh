#!/bin/bash

# 配置变量
APP_NAME="rtc-aigc-server"
APP_DIR=$(cd "$(dirname "$0")" && pwd)
APP_ENTRY="app.js"
PID_FILE="$APP_DIR/$APP_NAME.pid"
LOG_FILE="$APP_DIR/$APP_NAME.log"
NODE_MODULES="$APP_DIR/node_modules"
REGISTRY="https://registry.npmmirror.com"

# 颜色输出
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
NC='\033[0m' # No Color

# 日志函数
log_info() {
    echo -e "${GREEN}[INFO]${NC} $1"
}

log_warn() {
    echo -e "${YELLOW}[WARN]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

# 检查关键依赖模块是否存在
check_critical_modules() {
    local missing_modules=()
    local critical_modules=(
        "@volcengine/openapi"
        "@volcengine/tos-sdk"
        "koa"
        "koa-bodyparser"
        "koa2-cors"
        "node-fetch"
        "uuid"
    )
    
    for module in "${critical_modules[@]}"; do
        if [ ! -d "$NODE_MODULES/$module" ]; then
            missing_modules+=("$module")
        fi
    done
    
    if [ ${#missing_modules[@]} -gt 0 ]; then
        log_warn "检测到缺失的依赖模块: ${missing_modules[*]}"
        return 1
    fi
    return 0
}

# 检查并安装依赖
check_and_install_deps() {
    local need_install=false
    
    if [ ! -d "$NODE_MODULES" ]; then
        log_warn "未检测到 node_modules 目录，需要安装依赖"
        need_install=true
    else
        # 检查关键模块是否完整
        if ! check_critical_modules; then
            log_warn "依赖不完整，需要重新安装"
            need_install=true
        else
            log_info "依赖检查通过，跳过安装"
            return 0
        fi
    fi
    
    if [ "$need_install" = true ]; then
        log_info "开始安装依赖..."
        
        # 检查是否安装了 yarn
        if command -v yarn &> /dev/null; then
            log_info "使用 yarn 安装依赖（淘宝镜像源）..."
            yarn config set registry $REGISTRY
            # 清理缓存并强制重装
            yarn cache clean --force
            yarn install --force --network-timeout 100000
        else
            log_info "使用 npm 安装依赖（淘宝镜像源）..."
            npm config set registry $REGISTRY
            # 清理缓存并强制重装，使用 legacy-peer-deps 兼容 Node.js 20.x
            npm cache clean --force
            npm install --force --legacy-peer-deps --loglevel verbose
        fi
        
        if [ $? -eq 0 ]; then
            log_info "依赖安装成功"
            # 再次验证关键模块是否安装成功
            if ! check_critical_modules; then
                log_error "依赖安装后仍有模块缺失，请检查网络或包源配置"
                exit 1
            fi
        else
            log_error "依赖安装失败"
            exit 1
        fi
    fi
}

# 获取进程ID
get_pid() {
    if [ -f "$PID_FILE" ]; then
        cat "$PID_FILE"
    fi
}

# 检查进程是否运行
is_running() {
    local pid=$(get_pid)
    if [ -n "$pid" ]; then
        if ps -p $pid > /dev/null 2>&1; then
            return 0
        else
            # PID 文件存在但进程不存在，清理 PID 文件
            rm -f "$PID_FILE"
            return 1
        fi
    fi
    return 1
}

# 启动服务
start() {
    log_info "正在启动 $APP_NAME..."
    
    if is_running; then
        log_warn "服务已经在运行中，PID: $(get_pid)"
        return 1
    fi
    
    # 检查并安装依赖
    check_and_install_deps
    
    # 切换到应用目录
    cd "$APP_DIR"
    
    # 启动应用
    log_info "启动应用: node $APP_ENTRY"
    nohup node "$APP_ENTRY" >> "$LOG_FILE" 2>&1 &
    
    local pid=$!
    echo $pid > "$PID_FILE"
    
    # 等待一秒检查是否启动成功
    sleep 1
    
    if is_running; then
        log_info "服务启动成功，PID: $pid"
        log_info "日志文件: $LOG_FILE"
        return 0
    else
        log_error "服务启动失败，请查看日志: $LOG_FILE"
        rm -f "$PID_FILE"
        return 1
    fi
}

# 守护进程模式启动
daemon() {
    log_info "正在以守护进程模式启动 $APP_NAME..."
    
    if is_running; then
        log_warn "服务已经在运行中，PID: $(get_pid)"
        return 1
    fi
    
    # 检查并安装依赖
    check_and_install_deps
    
    # 切换到应用目录
    cd "$APP_DIR"
    
    # 使用 nohup 和 & 实现守护进程
    log_info "启动守护进程: node $APP_ENTRY"
    nohup node "$APP_ENTRY" >> "$LOG_FILE" 2>&1 &
    
    local pid=$!
    echo $pid > "$PID_FILE"
    
    # 等待检查启动状态
    sleep 2
    
    if is_running; then
        log_info "守护进程启动成功，PID: $pid"
        log_info "日志文件: $LOG_FILE"
        log_info "使用 'tail -f $LOG_FILE' 查看实时日志"
        return 0
    else
        log_error "守护进程启动失败，请查看日志: $LOG_FILE"
        rm -f "$PID_FILE"
        return 1
    fi
}

# 停止服务
stop() {
    log_info "正在停止 $APP_NAME..."
    
    if ! is_running; then
        log_warn "服务未运行"
        rm -f "$PID_FILE"
        return 1
    fi
    
    local pid=$(get_pid)
    log_info "发送终止信号到进程 $pid..."
    
    # 尝试优雅关闭
    kill $pid
    
    # 等待进程结束
    local count=0
    while is_running && [ $count -lt 10 ]; do
        sleep 1
        count=$((count + 1))
        echo -n "."
    done
    echo
    
    # 如果进程仍在运行，强制杀死
    if is_running; then
        log_warn "进程未响应，强制终止..."
        kill -9 $pid
        sleep 1
    fi
    
    if ! is_running; then
        log_info "服务已停止"
        rm -f "$PID_FILE"
        return 0
    else
        log_error "无法停止服务"
        return 1
    fi
}

# 查看状态
status() {
    if is_running; then
        local pid=$(get_pid)
        log_info "服务正在运行"
        echo "  PID: $pid"
        echo "  日志: $LOG_FILE"
        echo ""
        echo "进程信息:"
        ps -fp $pid
        return 0
    else
        log_warn "服务未运行"
        return 1
    fi
}

# 重启服务
restart() {
    log_info "正在重启 $APP_NAME..."
    stop
    sleep 2
    start
}

# 查看日志
logs() {
    if [ -f "$LOG_FILE" ]; then
        tail -f "$LOG_FILE"
    else
        log_warn "日志文件不存在: $LOG_FILE"
    fi
}

# 显示帮助信息
usage() {
    echo "使用方法: $0 {start|stop|restart|status|daemon|logs}"
    echo ""
    echo "命令说明:"
    echo "  start   - 启动服务"
    echo "  stop    - 停止服务"
    echo "  restart - 重启服务"
    echo "  status  - 查看服务状态"
    echo "  daemon  - 以守护进程模式启动服务"
    echo "  logs    - 查看实时日志"
    echo ""
    echo "示例:"
    echo "  $0 start       # 启动服务"
    echo "  $0 daemon      # 守护进程模式启动"
    echo "  $0 status      # 查看状态"
    echo "  $0 stop        # 停止服务"
    echo "  $0 restart     # 重启服务"
    echo "  $0 logs        # 查看日志"
}

# 主函数
main() {
    case "$1" in
        start)
            start
            ;;
        stop)
            stop
            ;;
        restart)
            restart
            ;;
        status)
            status
            ;;
        daemon)
            daemon
            ;;
        logs)
            logs
            ;;
        *)
            usage
            exit 1
            ;;
    esac
}

# 执行主函数
main "$@"
