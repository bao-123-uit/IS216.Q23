"use client";

import { DayPicker, type DayPickerProps } from "react-day-picker";
import { vi } from "date-fns/locale";
import { cn } from "@/lib/utils";

type CalendarProps = DayPickerProps;

function Calendar({ className, classNames, ...props }: CalendarProps) {
  return (
    <DayPicker
      locale={vi}
      showOutsideDays
      className={cn("p-3", className)}
      classNames={{
        months: "flex flex-col sm:flex-row space-y-4 sm:space-x-4 sm:space-y-0",
        month: "space-y-4",
        caption: "flex justify-center pt-1 relative items-center",
        caption_label: "text-sm font-medium",
        nav: "space-x-1 flex items-center",
        nav_button: "h-7 w-7 bg-transparent p-0 opacity-50 hover:opacity-100 inline-flex items-center justify-center rounded-md border border-gray-300",
        table: "w-full border-collapse space-y-1",
        head_row: "flex",
        head_cell: "text-gray-500 rounded-md w-9 font-normal text-[0.8rem]",
        row: "flex w-full mt-2",
        cell: "h-9 w-9 text-center text-sm relative",
        day: "h-9 w-9 p-0 font-normal rounded-md hover:bg-gray-100 inline-flex items-center justify-center",
        day_selected: "bg-blue-600 text-white hover:bg-blue-700",
        day_today: "bg-gray-100 font-semibold",
        day_outside: "text-gray-400 opacity-50",
        day_disabled: "text-gray-400 opacity-50",
        ...classNames,
      }}
      {...props}
    />
  );
}

export { Calendar };
export type { CalendarProps };
