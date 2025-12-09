/**
 * LLM 图片理解接口使用示例
 * 
 * 本示例展示了如何使用 visionUnderstanding 接口进行图片理解
 */

const fetch = require('node-fetch');

const API_BASE_URL = 'http://localhost:3001';

/**
 * 示例 1: 基础图片理解
 * 传入一张图片和问题，获取 LLM 的回答
 */
async function example1_BasicVisionUnderstanding() {
  console.log('\n========== 示例 1: 基础图片理解 ==========\n');

  const response = await fetch(`${API_BASE_URL}/visionUnderstanding`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({
      question: '这张图片的主要内容是什么？',
      imageUrls: [
        'https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png'
      ]
    })
  });

  const result = await response.json();
  
  if (result.ResponseMetadata.Error) {
    console.error('错误:', result.ResponseMetadata.Error.Message);
  } else {
    console.log('问题:', '这张图片的主要内容是什么？');
    console.log('回答:', result.Result.answer);
    console.log('Token 消耗:', result.Result.usage.total_tokens);
  }
}

/**
 * 示例 2: 多图片对比分析
 * 传入多张图片，让 LLM 进行对比分析
 */
async function example2_MultipleImagesComparison() {
  console.log('\n========== 示例 2: 多图片对比分析 ==========\n');

  const response = await fetch(`${API_BASE_URL}/visionUnderstanding`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({
      question: '请对比这两张图片的内容，找出它们的共同点和不同点。',
      imageUrls: [
        'https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png',
        'https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_2.png'
      ],
      detail: 'high',  // 使用高精度模式
      maxTokens: 500
    })
  });

  const result = await response.json();
  
  if (result.ResponseMetadata.Error) {
    console.error('错误:', result.ResponseMetadata.Error.Message);
  } else {
    console.log('问题:', '请对比这两张图片的内容，找出它们的共同点和不同点。');
    console.log('回答:', result.Result.answer);
    console.log('Token 消耗:', result.Result.usage.total_tokens);
  }
}

/**
 * 示例 3: 结合 TOS 使用
 * 先上传图片到 TOS，然后使用图片理解接口
 */
async function example3_WithTOSStorage() {
  console.log('\n========== 示例 3: 结合 TOS 使用 ==========\n');

  // 假设这是一张图片的 base64 编码（这里只是示例，实际使用时需要真实的图片数据）
  const imageBase64 = 'data:image/jpeg;base64,/9j/4AAQSkZJRg...'; // 简化示例

  try {
    // 步骤 1: 上传图片到 TOS
    console.log('步骤 1: 上传图片到 TOS...');
    const uploadResponse = await fetch(`${API_BASE_URL}/uploadToTOS`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        bucket: 'my-vision-bucket',
        key: `images/test-${Date.now()}.jpg`,
        content: imageBase64,
        contentType: 'image/jpeg'
      })
    });

    const uploadResult = await uploadResponse.json();
    if (uploadResult.ResponseMetadata.Error) {
      console.error('上传失败:', uploadResult.ResponseMetadata.Error.Message);
      return;
    }
    console.log('✓ 上传成功');

    // 步骤 2: 获取预签名 URL
    console.log('步骤 2: 获取预签名 URL...');
    const urlResponse = await fetch(`${API_BASE_URL}/getTOSPresignedUrl`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        bucket: 'my-vision-bucket',
        key: `images/test-${Date.now()}.jpg`,
        expires: 3600  // 1小时有效期
      })
    });

    const urlResult = await urlResponse.json();
    if (urlResult.ResponseMetadata.Error) {
      console.error('获取 URL 失败:', urlResult.ResponseMetadata.Error.Message);
      return;
    }
    const imageUrl = urlResult.Result.url;
    console.log('✓ 获取 URL 成功');

    // 步骤 3: 使用图片理解接口
    console.log('步骤 3: 调用图片理解接口...');
    const visionResponse = await fetch(`${API_BASE_URL}/visionUnderstanding`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        question: '请描述这张图片的内容',
        imageUrls: [imageUrl]
      })
    });

    const visionResult = await visionResponse.json();
    if (visionResult.ResponseMetadata.Error) {
      console.error('图片理解失败:', visionResult.ResponseMetadata.Error.Message);
      return;
    }

    console.log('✓ 图片理解成功');
    console.log('回答:', visionResult.Result.answer);

  } catch (error) {
    console.error('操作失败:', error.message);
  }
}

/**
 * 示例 4: 高精度图片细节分析
 * 使用 high detail 模式分析图片细节
 */
async function example4_HighDetailAnalysis() {
  console.log('\n========== 示例 4: 高精度图片细节分析 ==========\n');

  const response = await fetch(`${API_BASE_URL}/visionUnderstanding`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({
      question: '请详细描述图片中的文字内容和表格信息',
      imageUrls: [
        'https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png'
      ],
      detail: 'high',  // 高精度模式，适合识别文字和细节
      maxTokens: 1000
    })
  });

  const result = await response.json();
  
  if (result.ResponseMetadata.Error) {
    console.error('错误:', result.ResponseMetadata.Error.Message);
  } else {
    console.log('问题:', '请详细描述图片中的文字内容和表格信息');
    console.log('回答:', result.Result.answer);
    console.log('Token 消耗:', result.Result.usage.total_tokens);
    console.log('使用模型:', result.Result.model);
  }
}

/**
 * 示例 5: 指定特定模型
 * 使用特定的视觉理解模型
 */
async function example5_CustomModel() {
  console.log('\n========== 示例 5: 指定特定模型 ==========\n');

  const response = await fetch(`${API_BASE_URL}/visionUnderstanding`, {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json'
    },
    body: JSON.stringify({
      question: '这张图片展示了什么信息？',
      imageUrls: [
        'https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png'
      ],
      model: 'doubao-seed-1-6-251015',  // 指定模型
      detail: 'low',
      maxTokens: 300
    })
  });

  const result = await response.json();
  
  if (result.ResponseMetadata.Error) {
    console.error('错误:', result.ResponseMetadata.Error.Message);
  } else {
    console.log('问题:', '这张图片展示了什么信息？');
    console.log('回答:', result.Result.answer);
    console.log('使用模型:', result.Result.model);
  }
}

/**
 * 示例 6: 批量处理多张图片
 * 依次处理多张图片并汇总结果
 */
async function example6_BatchProcessing() {
  console.log('\n========== 示例 6: 批量处理多张图片 ==========\n');

  const images = [
    'https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_1.png',
    'https://ark-project.tos-cn-beijing.volces.com/doc_image/ark_demo_img_2.png'
  ];

  const results = [];

  for (let i = 0; i < images.length; i++) {
    console.log(`\n处理第 ${i + 1} 张图片...`);
    
    const response = await fetch(`${API_BASE_URL}/visionUnderstanding`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({
        question: '请简要描述这张图片的主要内容',
        imageUrls: [images[i]],
        maxTokens: 200
      })
    });

    const result = await response.json();
    
    if (result.ResponseMetadata.Error) {
      console.error(`图片 ${i + 1} 处理失败:`, result.ResponseMetadata.Error.Message);
    } else {
      results.push({
        imageUrl: images[i],
        answer: result.Result.answer,
        tokens: result.Result.usage.total_tokens
      });
      console.log(`✓ 图片 ${i + 1} 处理完成`);
    }

    // 避免请求过快，等待一小段时间
    await new Promise(resolve => setTimeout(resolve, 500));
  }

  console.log('\n========== 批量处理结果汇总 ==========');
  results.forEach((item, index) => {
    console.log(`\n图片 ${index + 1}:`);
    console.log('URL:', item.imageUrl);
    console.log('描述:', item.answer);
    console.log('Token 消耗:', item.tokens);
  });
}

/**
 * 运行所有示例
 */
async function runAllExamples() {
  console.log('========================================');
  console.log('LLM 图片理解接口使用示例');
  console.log('========================================');

  try {
    await example1_BasicVisionUnderstanding();
    await new Promise(resolve => setTimeout(resolve, 1000));

    await example2_MultipleImagesComparison();
    await new Promise(resolve => setTimeout(resolve, 1000));

    // 注意：示例 3 需要配置 TOS，如果未配置可以跳过
    // await example3_WithTOSStorage();
    // await new Promise(resolve => setTimeout(resolve, 1000));

    await example4_HighDetailAnalysis();
    await new Promise(resolve => setTimeout(resolve, 1000));

    await example5_CustomModel();
    await new Promise(resolve => setTimeout(resolve, 1000));

    await example6_BatchProcessing();

    console.log('\n========================================');
    console.log('所有示例运行完成！');
    console.log('========================================');
  } catch (error) {
    console.error('\n运行示例时出错:', error.message);
  }
}

// 运行示例
runAllExamples();

