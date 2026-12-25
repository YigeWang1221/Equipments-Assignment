import {
  AnalyticsOverview,
  BorrowBreakdownItem,
  BorrowRecord,
  BorrowTrendPoint,
  EquipmentItem,
  EquipmentUtilizationItem,
  ExportJob,
  MediaAsset,
  RevocationAuditEntry,
} from '../types';

export const MOCK_OVERVIEW: AnalyticsOverview = {
  totalEquipmentUnits: 248,
  borrowedUnits: 164,
  utilizationRate: 66.1,
  pendingApprovals: 14,
  overdueBorrows: 5,
  activeAssignments: 18,
};

export const MOCK_UTILIZATION: EquipmentUtilizationItem[] = [
  {
    equipmentId: 'EQ-101',
    name: 'STM32H7 Dev Kit',
    category: 'MCU Boards',
    total: 48,
    borrowed: 39,
    available: 9,
    utilizationPct: 81.3,
  },
  {
    equipmentId: 'EQ-102',
    name: 'Rigol 4-Ch Oscilloscope',
    category: 'Test & Measure',
    total: 24,
    borrowed: 19,
    available: 5,
    utilizationPct: 79.2,
  },
  {
    equipmentId: 'EQ-103',
    name: 'Saleae Logic Pro 16',
    category: 'Analyzers',
    total: 32,
    borrowed: 22,
    available: 10,
    utilizationPct: 68.8,
  },
  {
    equipmentId: 'EQ-104',
    name: 'Raspberry Pi 5 8GB',
    category: 'SBC',
    total: 50,
    borrowed: 31,
    available: 19,
    utilizationPct: 62.0,
  },
  {
    equipmentId: 'EQ-105',
    name: 'FPGA Artix-7 Board',
    category: 'FPGA',
    total: 34,
    borrowed: 21,
    available: 13,
    utilizationPct: 61.8,
  },
  {
    equipmentId: 'EQ-106',
    name: 'J-Link EDU Debugger',
    category: 'Debuggers',
    total: 60,
    borrowed: 32,
    available: 28,
    utilizationPct: 53.3,
  },
];

export const MOCK_BREAKDOWN: BorrowBreakdownItem[] = [
  { status: 'APPROVED', count: 52 },
  { status: 'RETURNED', count: 118 },
  { status: 'PENDING', count: 14 },
  { status: 'OVERDUE', count: 5 },
  { status: 'REJECTED', count: 9 },
];

export const MOCK_TRENDS: BorrowTrendPoint[] = [
  { date: 'May 01', requested: 14, approved: 12, returned: 9 },
  { date: 'May 02', requested: 18, approved: 16, returned: 11 },
  { date: 'May 03', requested: 11, approved: 10, returned: 14 },
  { date: 'May 04', requested: 9, approved: 8, returned: 7 },
  { date: 'May 05', requested: 22, approved: 19, returned: 12 },
  { date: 'May 06', requested: 26, approved: 23, returned: 15 },
  { date: 'May 07', requested: 21, approved: 20, returned: 18 },
  { date: 'May 08', requested: 19, approved: 17, returned: 16 },
  { date: 'May 09', requested: 28, approved: 24, returned: 21 },
  { date: 'May 10', requested: 15, approved: 13, returned: 17 },
  { date: 'May 11', requested: 12, approved: 11, returned: 10 },
  { date: 'May 12', requested: 31, approved: 27, returned: 19 },
  { date: 'May 13', requested: 29, approved: 25, returned: 22 },
  { date: 'May 14', requested: 24, approved: 21, returned: 20 },
];

export const MOCK_EQUIPMENT: EquipmentItem[] = [
  {
    id: 'EQ-101',
    code: 'EMB-STM32H7',
    name: 'STM32H743 Nucleo Dev Kit',
    category: 'MCU Boards',
    labRoom: 'Lab B-302',
    total: 48,
    used: 39,
    status: 'LOW_STOCK',
  },
  {
    id: 'EQ-102',
    code: 'TST-RIGOL-4C',
    name: 'Rigol DS1054Z 4-Ch Oscilloscope',
    category: 'Test & Measure',
    labRoom: 'Lab B-305',
    total: 24,
    used: 19,
    status: 'LOW_STOCK',
  },
  {
    id: 'EQ-103',
    code: 'ANL-SALEAE16',
    name: 'Saleae Logic Pro 16 Analyzer',
    category: 'Analyzers',
    labRoom: 'Lab B-302',
    total: 32,
    used: 22,
    status: 'AVAILABLE',
  },
  {
    id: 'EQ-104',
    code: 'SBC-RPI5-8G',
    name: 'Raspberry Pi 5 (8GB + NVMe Hat)',
    category: 'SBC',
    labRoom: 'Lab A-204',
    total: 50,
    used: 31,
    status: 'AVAILABLE',
  },
  {
    id: 'EQ-105',
    code: 'FPG-ARTIX7',
    name: 'Digilent Basys 3 Artix-7 FPGA',
    category: 'FPGA',
    labRoom: 'Lab C-108',
    total: 34,
    used: 34,
    status: 'OUT_OF_STOCK',
  },
  {
    id: 'EQ-106',
    code: 'DBG-JLINK',
    name: 'SEGGER J-Link EDU Mini Debugger',
    category: 'Debuggers',
    labRoom: 'Lab B-302',
    total: 60,
    used: 32,
    status: 'AVAILABLE',
  },
];

export const MOCK_BORROWS: BorrowRecord[] = [
  {
    id: 'BR-2026-0841',
    equipmentId: 'EQ-101',
    equipmentName: 'STM32H743 Nucleo Dev Kit',
    studentId: 'stu_20230142',
    studentName: 'Lin Wei',
    quantity: 2,
    purpose: 'Lab 4: DMA & FreeRTOS Real-Time Motor Control',
    status: 'PENDING',
    requestedAt: '2026-05-14T09:15:00Z',
    dueAt: '2026-05-21T17:00:00Z',
    updatedAt: '2026-05-14T09:15:00Z',
  },
  {
    id: 'BR-2026-0839',
    equipmentId: 'EQ-102',
    equipmentName: 'Rigol DS1054Z 4-Ch Oscilloscope',
    studentId: 'stu_20230089',
    studentName: 'Maya Chen',
    quantity: 1,
    purpose: 'I2C / SPI bus timing capture for sensor fusion',
    status: 'PENDING',
    requestedAt: '2026-05-14T08:40:00Z',
    dueAt: '2026-05-19T17:00:00Z',
    updatedAt: '2026-05-14T08:40:00Z',
  },
  {
    id: 'BR-2026-0832',
    equipmentId: 'EQ-103',
    equipmentName: 'Saleae Logic Pro 16 Analyzer',
    studentId: 'stu_20230204',
    studentName: 'Alex Rivera',
    quantity: 1,
    purpose: 'CAN-FD protocol decoding & verification',
    status: 'APPROVED',
    requestedAt: '2026-05-12T14:20:00Z',
    dueAt: '2026-05-18T17:00:00Z',
    updatedAt: '2026-05-12T15:02:00Z',
  },
  {
    id: 'BR-2026-0815',
    equipmentId: 'EQ-105',
    equipmentName: 'Digilent Basys 3 Artix-7 FPGA',
    studentId: 'stu_20230117',
    studentName: 'Jordan Park',
    quantity: 1,
    purpose: 'Pipelined RISC-V Verilog synthesis capstone',
    status: 'OVERDUE',
    requestedAt: '2026-05-02T10:00:00Z',
    dueAt: '2026-05-10T17:00:00Z',
    updatedAt: '2026-05-11T00:01:00Z',
  },
  {
    id: 'BR-2026-0804',
    equipmentId: 'EQ-104',
    equipmentName: 'Raspberry Pi 5 (8GB + NVMe Hat)',
    studentId: 'stu_20230142',
    studentName: 'Lin Wei',
    quantity: 1,
    purpose: 'Edge inference benchmark with OpenCV',
    status: 'RETURNED',
    requestedAt: '2026-05-01T11:30:00Z',
    dueAt: '2026-05-08T17:00:00Z',
    updatedAt: '2026-05-07T16:45:00Z',
  },
  {
    id: 'BR-2026-0798',
    equipmentId: 'EQ-106',
    equipmentName: 'SEGGER J-Link EDU Mini Debugger',
    studentId: 'stu_20230256',
    studentName: 'Sora Takahashi',
    quantity: 3,
    purpose: 'Requested extra units beyond lab quota',
    status: 'REJECTED',
    requestedAt: '2026-04-30T13:10:00Z',
    dueAt: '2026-05-06T17:00:00Z',
    updatedAt: '2026-04-30T14:00:00Z',
  },
];

export const MOCK_MEDIA_ASSETS: MediaAsset[] = [
  {
    id: 'MED-901',
    fileName: 'lab04-stm32-dma-demo.mp4',
    contentType: 'video/mp4',
    sizeBytes: 48_234_496,
    objectKey: 'assignments/2026/lab04-stm32-dma-demo.mp4',
    streamUrl: '/media/assignments/2026/lab04-stm32-dma-demo.mp4',
    uploadedAt: '2026-05-14T08:12:00Z',
    rangeSupported: true,
  },
  {
    id: 'MED-884',
    fileName: 'oscilloscope-spi-capture.mp4',
    contentType: 'video/mp4',
    sizeBytes: 124_780_544,
    objectKey: 'assignments/2026/oscilloscope-spi-capture.mp4',
    streamUrl: '/media/assignments/2026/oscilloscope-spi-capture.mp4',
    uploadedAt: '2026-05-12T19:40:00Z',
    rangeSupported: true,
  },
];

export const MOCK_EXPORT_JOBS: ExportJob[] = [
  {
    id: 'EXP-4012',
    type: 'GRADES_EXCEL',
    targetId: 'CLS-EMB-2026A',
    label: 'Embedded Systems 2026-A — Bulk Grades (.xlsx)',
    status: 'COMPLETED',
    progress: 100,
    downloadUrl: '/api/v1/exports/EXP-4012/download',
    createdBy: 'prof.zhang',
    createdAt: '2026-05-14T08:05:00Z',
    completedAt: '2026-05-14T08:05:14Z',
  },
  {
    id: 'EXP-4011',
    type: 'SUBMISSIONS_ZIP',
    targetId: 'WRK-LAB04',
    label: 'Lab 4 Submissions — Sanitized PDF + QR Archive (.zip)',
    status: 'PROCESSING',
    progress: 64,
    createdBy: 'prof.zhang',
    createdAt: '2026-05-14T09:10:00Z',
  },
  {
    id: 'EXP-4009',
    type: 'SUBMISSIONS_ZIP',
    targetId: 'WRK-LAB03',
    label: 'Lab 3 Submissions — Sanitized PDF + QR Archive (.zip)',
    status: 'COMPLETED',
    progress: 100,
    downloadUrl: '/api/v1/exports/EXP-4009/download',
    createdBy: 'admin',
    createdAt: '2026-05-11T16:22:00Z',
    completedAt: '2026-05-11T16:23:02Z',
  },
];

export const MOCK_REVOCATIONS: RevocationAuditEntry[] = [
  {
    id: 'REV-101',
    userId: 'stu_20220911',
    revokedBy: 'admin',
    revokedAt: '2026-05-13T18:22:00Z',
    reason: 'Lost lab workstation session — forced JWT blacklist',
    mode: 'DEMO',
  },
];

export const DEFAULT_ASSIGNMENT_MARKDOWN = `# Lab 4: STM32H7 DMA & Real-Time Motor Control

## Objectives
- Configure **TIM1 PWM** complementary outputs with dead-time insertion.
- Stream ADC current-sense readings via **DMA1 Stream 0** without CPU stalls.
- Capture a 1080p oscilloscope verification clip and attach it using the **Direct-to-MinIO** uploader.

## Deliverables Checklist

| Deliverable | Format | Max Size | Notes |
| --- | --- | --- | --- |
| Firmware Report | Markdown / Rich Text | 10 MB | Sanitized before PDF archival |
| Scope Demo Video | MP4 / WebM | 320 MB | Streamed via Nginx HTTP Range |
| Logic Trace | CSV / Screenshot | 25 MB | Include SPI clock frequency |

## Reference Snippet

\`\`\`c
void HAL_ADC_ConvCpltCallback(ADC_HandleTypeDef *hadc) {
  if (hadc->Instance == ADC1) {
    motor_ctrl_update_torque(adc_dma_buf, ADC_BUF_LEN);
  }
}
\`\`\`

> **Note:** Submissions are automatically compiled into QR-stamped PDFs in the Async Export Center.
`;
