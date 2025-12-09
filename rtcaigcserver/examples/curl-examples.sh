#!/bin/bash

# LLM 图片理解接口 - curl 测试示例
# 使用方法：bash examples/curl-examples.sh

API_BASE_URL="http://localhost:3001"

echo "=========================================="
echo "LLM 图片理解接口 - curl 测试示例"
echo "=========================================="

# 示例 1: 单张图片理解
echo ""
echo "========== 示例 1: 单张图片理解 =========="
echo ""
curl -X POST "${API_BASE_URL}/visionUnderstanding" \
  -H "Content-Type: application/json" \
  -d '{
    "question": "支持输入图片的模型系列是哪个？",
    "imageUrls": [
      "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png"
    ],
    "detail": "low",
    "maxTokens": 300
  }' | jq '.'

echo ""
echo "按回车继续下一个示例..."
read

# 示例 2: 多张图片理解
echo ""
echo "========== 示例 2: 多张图片理解 =========="
echo ""
curl -X POST "${API_BASE_URL}/visionUnderstanding" \
  -H "Content-Type: application/json" \
  -d '{
    "question": "支持输入图片的模型系列是哪个？同时，豆包应用场景有哪些？",
    "imageUrls": [
      "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png",
      "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_2.png"
    ],
    "detail": "high",
    "maxTokens": 500
  }' | jq '.'

echo ""
echo "按回车继续下一个示例..."
read

# 示例 3: 高精度模式
echo ""
echo "========== 示例 3: 高精度模式 =========="
echo ""
curl -X POST "${API_BASE_URL}/visionUnderstanding" \
  -H "Content-Type: application/json" \
  -d '{
    "question": "请详细描述图片中的文字内容和表格信息",
    "imageUrls": [
      "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png"
    ],
    "detail": "high",
    "maxTokens": 1000
  }' | jq '.'

echo ""
echo "按回车继续下一个示例..."
read

# 示例 4: 指定模型
echo ""
echo "========== 示例 4: 指定模型 =========="
echo ""
curl -X POST "${API_BASE_URL}/visionUnderstanding" \
  -H "Content-Type: application/json" \
  -d '{
    "question": "这张图片展示了什么信息？",
    "imageUrls": [
      "https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png"
    ],
    "model": "doubao-seed-1-6-251015",
    "detail": "low",
    "maxTokens": 300
  }' | jq '.'

echo ""
echo "=========================================="
echo "所有示例测试完成！"
echo "=========================================="

