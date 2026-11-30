package com.donations.donations.util;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

public class PdfReceiptGenerator {

    private static final double KAPPA = 0.5522847498;

    public static byte[] generateReceipt(
            String supporterEmail,
            String creatorName,
            String amount,
            String reference,
            String method
    ) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm");
            String emissionDate = LocalDateTime.now().format(formatter);
            String paymentMethod = formatMethod(method);
            String supporter = (supporterEmail != null && !supporterEmail.isBlank()) ? supporterEmail.trim() : "Anónimo";
            String creator = (creatorName != null && !creatorName.isBlank()) ? creatorName.trim() : "Criador Txopa";
            String safeRef = (reference != null && !reference.isBlank()) ? reference.trim() : "TX-000000";
            String safeAmount = (amount != null && !amount.isBlank()) ? amount.trim() : "0";

            ByteArrayOutputStream stream = new ByteArrayOutputStream();

            // 1. Canvas Apple Alabaster (#F5F5F7)
            write(stream, "0.961 0.961 0.969 rg\n");
            write(stream, "0 0 595 842 re f\n");

            // 2. Cartão Principal Branco Puro (#FFFFFF) com cantos arredondados e borda subtil
            write(stream, "1 1 1 rg\n");
            roundedRectPath(stream, 36, 54, 523, 748, 18);
            write(stream, "f\n");

            write(stream, "0.895 0.902 0.918 RG 0.8 w\n");
            roundedRectPath(stream, 36, 54, 523, 748, 18);
            write(stream, "S\n");

            // 3. Faixa superior subtil em Esmeralda Txopa (#13A06E) dentro do cabeçalho
            // Ícone quadrado arredondado "T" (#13A06E)
            write(stream, "0.075 0.627 0.431 rg\n");
            roundedRectPath(stream, 64, 734, 34, 34, 9);
            write(stream, "f\n");
            write(stream, "BT /F2 17 Tf 1 1 1 rg 75.5 745 Td (T) Tj ET\n");

            // Marca Txopa + Tagline
            write(stream, "BT /F2 18 Tf 0.11 0.12 0.14 rg 108 751 Td (Txopa) Tj ET\n");
            write(stream, "BT /F1 9 Tf 0.45 0.47 0.52 rg 108 737 Td (Apoie quem você admira) Tj ET\n");

            // Pill direita: RECIBO OFICIAL
            write(stream, "0.935 0.965 0.950 rg\n");
            roundedRectPath(stream, 422, 740, 109, 24, 12);
            write(stream, "f\n");
            write(stream, "0.76 0.89 0.82 RG 0.7 w\n");
            roundedRectPath(stream, 422, 740, 109, 24, 12);
            write(stream, "S\n");
            write(stream, "BT /F2 8.5 Tf 0.045 0.46 0.30 rg 438 749 Td (RECIBO OFICIAL) Tj ET\n");

            // Linha divisória hairline abaixo do cabeçalho
            write(stream, "0.92 0.925 0.935 RG 0.7 w 64 714 m 531 714 l S\n");

            // 4. Cartão Hero do Valor (Fundo Sage suave #F1FAF5 + borda esmeralda)
            write(stream, "0.945 0.980 0.961 rg\n");
            roundedRectPath(stream, 64, 608, 467, 86, 14);
            write(stream, "f\n");
            write(stream, "0.78 0.90 0.84 RG 0.8 w\n");
            roundedRectPath(stream, 64, 608, 467, 86, 14);
            write(stream, "S\n");

            write(stream, "BT /F2 8.5 Tf 0.36 0.46 0.41 rg 84 670 Td (VALOR DO APOIO) Tj ET\n");
            write(stream, "BT /F2 26 Tf 0.045 0.46 0.30 rg 84 636 Td (" + escapePdf(safeAmount + " MT") + ") Tj ET\n");
            write(stream, "BT /F1 9 Tf 0.42 0.46 0.50 rg 84 620 Td (Processado e creditado na conta do criador) Tj ET\n");

            // Pill de estado: CONFIRMADO (#13A06E)
            write(stream, "0.075 0.627 0.431 rg\n");
            roundedRectPath(stream, 408, 639, 102, 26, 13);
            write(stream, "f\n");
            write(stream, "BT /F2 9 Tf 1 1 1 rg 426 649 Td (CONFIRMADO) Tj ET\n");

            // 5. Secção: Detalhes da Transação
            write(stream, "BT /F2 10.5 Tf 0.11 0.12 0.14 rg 64 574 Td (Detalhes da Transação) Tj ET\n");
            write(stream, "BT /F1 8.5 Tf 0.48 0.50 0.55 rg 418 574 Td (" + escapePdf("Ref: " + safeRef) + ") Tj ET\n");

            // Caixa da tabela arredondada
            write(stream, "0.985 0.986 0.990 rg\n");
            roundedRectPath(stream, 64, 388, 467, 172, 12);
            write(stream, "f\n");
            write(stream, "0.90 0.91 0.93 RG 0.8 w\n");
            roundedRectPath(stream, 64, 388, 467, 172, 12);
            write(stream, "S\n");

            String[][] rows = new String[][]{
                    {"Referência", safeRef},
                    {"Data de Emissão", emissionDate},
                    {"Método de Pagamento", paymentMethod},
                    {"Criador Beneficiário", creator},
                    {"Apoiante", supporter}
            };

            int rowTopY = 526;
            for (int i = 0; i < rows.length; i++) {
                String label = rows[i][0];
                String value = truncate(rows[i][1], 44);
                int textY = rowTopY + 11;

                write(stream, "BT /F1 9.5 Tf 0.46 0.48 0.53 rg 82 " + textY + " Td (" + escapePdf(label) + ") Tj ET\n");
                write(stream, "BT /F2 9.5 Tf 0.11 0.12 0.14 rg 255 " + textY + " Td (" + escapePdf(value) + ") Tj ET\n");

                if (i < rows.length - 1) {
                    write(stream, "0.91 0.92 0.94 RG 0.6 w 80 " + rowTopY + " m 515 " + rowTopY + " l S\n");
                }
                rowTopY -= 34;
            }

            // 6. Caixa de Verificação Digital (Estilo Apple Card)
            write(stream, "0.965 0.968 0.975 rg\n");
            roundedRectPath(stream, 64, 286, 467, 78, 12);
            write(stream, "f\n");
            write(stream, "0.90 0.91 0.93 RG 0.7 w\n");
            roundedRectPath(stream, 64, 286, 467, 78, 12);
            write(stream, "S\n");

            // Pequeno indicador verde à esquerda
            write(stream, "0.075 0.627 0.431 rg\n");
            roundedRectPath(stream, 80, 336, 8, 8, 4);
            write(stream, "f\n");

            write(stream, "BT /F2 9.5 Tf 0.11 0.12 0.14 rg 96 336 Td (Comprovativo Electrónico Verificado) Tj ET\n");
            write(stream, "BT /F1 8.5 Tf 0.44 0.46 0.51 rg 80 318 Td (Este documento confirma o processamento do seu apoio através da plataforma Txopa.) Tj ET\n");
            write(stream, "BT /F1 8.5 Tf 0.44 0.46 0.51 rg 80 304 Td (Os fundos foram creditados na carteira do criador em conformidade com os termos vigentes.) Tj ET\n");

            // 7. Rodapé dentro do cartão
            write(stream, "0.92 0.925 0.935 RG 0.7 w 64 114 m 531 114 l S\n");
            write(stream, "BT /F2 9 Tf 0.11 0.12 0.14 rg 64 94 Td (Txopa Moçambique) Tj ET\n");
            write(stream, "BT /F1 8 Tf 0.48 0.50 0.55 rg 64 79 Td (Suporte: suporte@txopa.co.mz  ·  Maputo, Moçambique) Tj ET\n");
            write(stream, "BT /F1 8 Tf 0.045 0.46 0.30 rg 360 94 Td (Obrigado por apoiar criadores locais!) Tj ET\n");

            byte[] streamBytes = stream.toByteArray();

            long[] offsets = new long[7];
            write(out, "%PDF-1.4\n");

            offsets[1] = out.size();
            write(out, "1 0 obj\n<< /Type /Catalog /Pages 2 0 R >>\nendobj\n");

            offsets[2] = out.size();
            write(out, "2 0 obj\n<< /Type /Pages /Kids [3 0 R] /Count 1 >>\nendobj\n");

            offsets[3] = out.size();
            write(out, "3 0 obj\n<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R /F2 6 0 R >> >> >>\nendobj\n");

            offsets[4] = out.size();
            write(out, "4 0 obj\n<< /Length " + streamBytes.length + " >>\nstream\n");
            out.write(streamBytes);
            write(out, "\nendstream\nendobj\n");

            offsets[5] = out.size();
            write(out, "5 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica /Encoding /WinAnsiEncoding >>\nendobj\n");

            offsets[6] = out.size();
            write(out, "6 0 obj\n<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica-Bold /Encoding /WinAnsiEncoding >>\nendobj\n");

            long xrefOffset = out.size();
            write(out, "xref\r\n");
            write(out, "0 7\r\n");
            write(out, "0000000000 65535 f \r\n");
            for (int i = 1; i <= 6; i++) {
                write(out, String.format(Locale.ROOT, "%010d 00000 n \r\n", offsets[i]));
            }

            write(out, "trailer\r\n<< /Size 7 /Root 1 0 R >>\r\nstartxref\r\n" + xrefOffset + "\r\n%%EOF\r\n");

            return out.toByteArray();
        } catch (IOException e) {
            throw new RuntimeException("Erro ao gerar recibo PDF", e);
        }
    }

    private static void roundedRectPath(
            ByteArrayOutputStream stream,
            double x,
            double y,
            double w,
            double h,
            double r
    ) throws IOException {
        double k = r * KAPPA;
        write(stream, String.format(Locale.ROOT, "%.2f %.2f m\n", x + r, y));
        write(stream, String.format(Locale.ROOT, "%.2f %.2f l\n", x + w - r, y));
        write(stream, String.format(Locale.ROOT, "%.2f %.2f %.2f %.2f %.2f %.2f c\n", x + w - r + k, y, x + w, y + r - k, x + w, y + r));
        write(stream, String.format(Locale.ROOT, "%.2f %.2f l\n", x + w, y + h - r));
        write(stream, String.format(Locale.ROOT, "%.2f %.2f %.2f %.2f %.2f %.2f c\n", x + w, y + h - r + k, x + w - r + k, y + h, x + w - r, y + h));
        write(stream, String.format(Locale.ROOT, "%.2f %.2f l\n", x + r, y + h));
        write(stream, String.format(Locale.ROOT, "%.2f %.2f %.2f %.2f %.2f %.2f c\n", x + r - k, y + h, x, y + h - r + k, x, y + h - r));
        write(stream, String.format(Locale.ROOT, "%.2f %.2f l\n", x, y + r));
        write(stream, String.format(Locale.ROOT, "%.2f %.2f %.2f %.2f %.2f %.2f c h\n", x, y + r - k, x + r - k, y, x + r, y));
    }

    private static String formatMethod(String method) {
        if (method == null || method.isBlank()) return "M-Pesa / e-Mola";
        String upper = method.trim().toUpperCase(Locale.ROOT);
        if ("MPESA".equals(upper)) return "Vodacom M-Pesa";
        if ("EMOLA".equals(upper)) return "Movitel e-Mola";
        return method.trim();
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max - 3) + "...";
    }

    private static void write(ByteArrayOutputStream out, String text) throws IOException {
        out.write(text.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static String escapePdf(String input) {
        if (input == null) return "";
        StringBuilder sb = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (c == '\\') {
                sb.append("\\\\");
            } else if (c == '(') {
                sb.append("\\(");
            } else if (c == ')') {
                sb.append("\\)");
            } else if ((c >= 0x20 && c <= 0x7E) || (c >= 0xA0 && c <= 0xFF)) {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
