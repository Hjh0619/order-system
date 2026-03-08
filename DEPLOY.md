# 博耐高不锈钢厨柜订单查询系统 - 云服务器部署说明

## 一、部署前准备（本地/项目）

### 1. 静态资源

- **logo.png**：请将项目根目录下的 `logo.png` 复制到 `src/main/resources/static/`，这样打成的 jar 里才会包含 logo，页面上才能正常显示。
- 确认 `src/main/resources/static/` 下已有 `index.html`、`admin.html`、`login.html`。

### 2. 打包

在项目根目录执行：

```bash
mvn clean package -DskipTests
```

完成后在 `target/` 下会生成 **`simple-order-system-1.0.0.jar`**（可执行 jar，内含依赖）。

### 3. 数据库脚本（在服务器 MySQL 中执行）

首次部署时在云服务器的 MySQL 里执行以下 SQL（库名、表结构）：

```sql
CREATE DATABASE IF NOT EXISTS `order_db` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `order_db`;

CREATE TABLE IF NOT EXISTS `orders` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `customer_name` VARCHAR(100) NOT NULL COMMENT '下单人',
  `address` VARCHAR(255) NOT NULL COMMENT '下单地址',
  `phone` VARCHAR(20) NOT NULL COMMENT '下单人手机号码',
  `created_at` DATETIME NOT NULL COMMENT '下单时间',
  PRIMARY KEY (`id`),
  KEY `idx_phone_created_at` (`phone`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='订单表';
```

---

## 二、云服务器环境准备

### 1. 安装 JDK 17

- **CentOS / Rocky / Alma**（示例）：

```bash
sudo yum install -y java-17-openjdk java-17-openjdk-devel
java -version
```

- **Ubuntu / Debian**：

```bash
sudo apt update
sudo apt install -y openjdk-17-jdk
java -version
```

### 2. 安装并配置 MySQL 8

- 安装 MySQL 8，并设置 root 密码、允许本地连接。
- 创建数据库和表（执行上面第一节的 SQL）。
- 若应用与 MySQL 在同一台机，`application.properties` 里 `url` 用 `localhost:3306` 即可；若 MySQL 在另一台机，把 `localhost` 改为该机内网 IP，并确保 3306 端口互通。

### 3. 防火墙

- 若直接访问 3000 端口，放行 3000：

```bash
# CentOS/RHEL (firewalld)
sudo firewall-cmd --permanent --add-port=3000/tcp
sudo firewall-cmd --reload

# Ubuntu (ufw)
sudo ufw allow 3000/tcp
sudo ufw reload
```

- 若前面有 Nginx，只对外开 80/443，则无需开放 3000。

---

## 三、上传与运行

### 1. 上传 jar

将本地的 `target/simple-order-system-1.0.0.jar` 上传到云服务器，例如目录 `/opt/order/`：

```bash
mkdir -p /opt/order
# 使用 scp、sftp、FTP 等上传 simple-order-system-1.0.0.jar 到 /opt/order/
```

### 2. 使用环境变量（推荐）

生产环境不要把数据库密码写在配置文件里，建议用环境变量：

```bash
export MYSQL_USER=root
export MYSQL_PASSWORD=你的MySQL密码
```

### 3. 启动方式

**方式 A：前台运行（仅测试用）**

```bash
cd /opt/order
java -jar simple-order-system-1.0.0.jar --spring.profiles.active=prod
```

**方式 B：后台运行（nohup）**

```bash
cd /opt/order
nohup java -jar simple-order-system-1.0.0.jar --spring.profiles.active=prod > app.log 2>&1 &
```

**方式 C：systemd 服务（推荐，开机自启、方便重启）**

创建 `/etc/systemd/system/order-app.service`：

```ini
[Unit]
Description=博耐高不锈钢厨柜订单查询系统
After=network.target mysql.service

[Service]
Type=simple
User=root
WorkingDirectory=/opt/order
Environment="MYSQL_USER=root"
Environment="MYSQL_PASSWORD=你的MySQL密码"
ExecStart=/usr/bin/java -jar /opt/order/simple-order-system-1.0.0.jar --spring.profiles.active=prod
Restart=on-failure
RestartSec=10

[Install]
WantedBy=multi-user.target
```

然后：

```bash
sudo systemctl daemon-reload
sudo systemctl enable order-app
sudo systemctl start order-app
sudo systemctl status order-app
```

---

## 四、生产环境配置说明

- 项目已增加 **`application-prod.properties`**，通过 `--spring.profiles.active=prod` 启用。
- 生产环境下会：
  - 关闭 SQL 日志（`show-sql=false`）。
  - 使用 `ddl-auto=validate`，不自动改表结构，避免误操作；**首次部署前请先在 MySQL 中执行上面的建表 SQL**。
- 数据库账号密码可通过环境变量覆盖：
  - `MYSQL_USER`
  - `MYSQL_PASSWORD`
- 若 MySQL 不在本机，需在 `application-prod.properties` 中把 `spring.datasource.url` 里的 `localhost` 改为实际 IP 或主机名，或通过环境变量 `SPRING_DATASOURCE_URL` 覆盖。

---

## 五、可选：Nginx 反向代理（80/443）

若希望用域名通过 80/443 访问，可在同一台服务器安装 Nginx，做反向代理到 3000 端口，例如：

```nginx
server {
    listen 80;
    server_name 你的域名或服务器公网IP;
    location / {
        proxy_pass http://127.0.0.1:3000;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

配置后重载 Nginx，防火墙只需开放 80（及 443 若配置 HTTPS）。

---

## 六、部署检查清单

| 项目 | 说明 |
|------|------|
| logo.png | 已复制到 `src/main/resources/static/logo.png` 后再打包 |
| 打包 | 执行 `mvn clean package -DskipTests`，得到 jar |
| MySQL | 已建库 `order_db` 和表 `orders`，账号密码正确 |
| JDK 17 | 已安装且 `java -version` 为 17 |
| 端口 | 应用监听 0.0.0.0:3000；防火墙或 Nginx 已放行 |
| 生产配置 | 使用 `--spring.profiles.active=prod`，密码用环境变量 |
| 管理后台 | 通过 `http://服务器IP:3000/login.html` 登录后进入管理端 |

按上述步骤准备并部署后，外网即可通过 **http://服务器公网IP:3000/** 访问用户查询页，通过 **http://服务器公网IP:3000/login.html** 登录管理后台。
